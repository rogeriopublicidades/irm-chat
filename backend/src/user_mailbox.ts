import { DurableObject } from 'cloudflare:workers';
import { verifyJwt } from './crypto';
import { sendWakeUpPush } from './fcm';
import { ClientWsFrame, Env, ServerWsFrame } from './types';

type QueuedFrameRow = {
  id: string;
  payload: string;
  created_at: number;
};

interface WsAttachment {
  userId: string | null;
  nick: string | null;
  authenticated: boolean;
}

export class UserMailbox extends DurableObject<Env> {
  private sql: SqlStorage;

  constructor(ctx: DurableObjectState, env: Env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec(`
      CREATE TABLE IF NOT EXISTS pending_queue (
        id TEXT PRIMARY KEY,
        payload TEXT NOT NULL,
        created_at INTEGER NOT NULL
      );
    `);
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);

    if (url.pathname === '/ws') {
      if (request.headers.get('Upgrade') !== 'websocket') {
        return new Response('Expected WebSocket', { status: 426 });
      }
      const userId = request.headers.get('X-Auth-User-Id');
      const nick = request.headers.get('X-Auth-Nick');

      const pair = new WebSocketPair();
      const [client, server] = Object.values(pair);

      const attachment: WsAttachment = {
        userId: userId || null,
        nick: nick || null,
        authenticated: Boolean(userId),
      };

      this.ctx.acceptWebSocket(server);
      server.serializeAttachment(attachment);

      if (attachment.authenticated && attachment.userId && attachment.nick) {
        this.sendJson(server, {
          type: 'auth_ok',
          user_id: attachment.userId,
          nick: attachment.nick,
        });
        await this.flushQueue(server);
        await this.broadcastPresence(attachment.userId, true);
      }

      return new Response(null, { status: 101, webSocket: client });
    }

    if (url.pathname === '/internal/deliver' && request.method === 'POST') {
      const body = (await request.json()) as {
        queue_id?: string;
        persist_until_ack: boolean;
        frame: ServerWsFrame;
        target_user_id: string;
      };

      const serialized = JSON.stringify(body.frame);
      if (body.persist_until_ack && body.queue_id) {
        this.sql.exec(
          'INSERT OR REPLACE INTO pending_queue (id, payload, created_at) VALUES (?, ?, ?)',
          body.queue_id,
          serialized,
          Date.now()
        );
      }

      const activeSockets = this.getAuthenticatedSockets();
      if (activeSockets.length > 0) {
        for (const ws of activeSockets) {
          this.sendJson(ws, body.frame);
        }
        // ACKs don't carry message content and can be purged once pushed to an active sender socket;
        // actual messages (`msg:...`) stay in Cloudflare until the recipient device returns a `delivered` ACK.
        if (body.queue_id && body.queue_id.startsWith('ack:')) {
          this.sql.exec('DELETE FROM pending_queue WHERE id = ?', body.queue_id);
        }
      } else if (body.persist_until_ack && body.frame.type === 'msg') {
        const row = await this.env.DB.prepare('SELECT fcm_token FROM users WHERE id = ?')
          .bind(body.target_user_id)
          .first<{ fcm_token: string | null }>();
        await sendWakeUpPush(this.env, row?.fcm_token ?? null);
      }

      return Response.json({ delivered_online: activeSockets.length > 0 });
    }

    if (url.pathname === '/internal/status' && request.method === 'GET') {
      const online = this.getAuthenticatedSockets().length > 0;
      return Response.json({ online });
    }

    return new Response('Not found', { status: 404 });
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (typeof message !== 'string') return;
    let frame: ClientWsFrame;
    try {
      frame = JSON.parse(message) as ClientWsFrame;
    } catch {
      this.sendJson(ws, { type: 'error', code: 'BAD_JSON', message: 'Invalid JSON frame' });
      return;
    }

    const attachment = (ws.deserializeAttachment() as WsAttachment | null) ?? {
      userId: null,
      nick: null,
      authenticated: false,
    };

    if (frame.type === 'auth') {
      const payload = await verifyJwt(frame.token, this.env.JWT_SECRET);
      if (!payload) {
        this.sendJson(ws, { type: 'auth_error', reason: 'Token inválido ou expirado' });
        ws.close(4001, 'Unauthorized');
        return;
      }
      if (attachment.authenticated && attachment.userId === payload.sub) {
        this.sendJson(ws, { type: 'auth_ok', user_id: payload.sub, nick: payload.nick });
        return;
      }
      const nextAttachment: WsAttachment = {
        userId: payload.sub,
        nick: payload.nick,
        authenticated: true,
      };
      ws.serializeAttachment(nextAttachment);
      this.sendJson(ws, { type: 'auth_ok', user_id: payload.sub, nick: payload.nick });
      await this.flushQueue(ws);
      await this.broadcastPresence(payload.sub, true);
      return;
    }

    if (!attachment.authenticated || !attachment.userId) {
      this.sendJson(ws, { type: 'auth_error', reason: 'Autenticação necessária' });
      return;
    }

    if (frame.type === 'ping') {
      this.sendJson(ws, { type: 'pong', ts: frame.ts });
      return;
    }

    if (frame.type === 'msg') {
      const approved = await this.isApprovedPair(attachment.userId, frame.to);
      if (!approved) {
        this.sendJson(ws, {
          type: 'error',
          code: 'NOT_AUTHORIZED',
          message: 'Contato não autorizado para troca de mensagens',
        });
        return;
      }

      const senderRow = await this.env.DB.prepare('SELECT nick FROM users WHERE id = ?')
        .bind(attachment.userId)
        .first<{ nick: string }>();

      const outbound: ServerWsFrame = {
        type: 'msg',
        msg_id: frame.msg_id,
        from: attachment.userId,
        from_nick: senderRow?.nick ?? attachment.nick ?? attachment.userId,
        to: frame.to,
        text: frame.text,
        kind: frame.kind,
        sent_at: frame.sent_at,
      };

      await this.deliverToUser(frame.to, {
        queue_id: `msg:${frame.msg_id}`,
        persist_until_ack: true,
        frame: outbound,
        target_user_id: frame.to,
      });

      // Notify sender that server accepted the message
      this.sendJson(ws, {
        type: 'ack',
        msg_id: frame.msg_id,
        to: attachment.userId,
        status: 'server',
        at: Math.floor(Date.now() / 1000),
      });
      return;
    }

    if (frame.type === 'ack') {
      if (frame.status === 'delivered') {
        // Permanently delete queued message from this recipient's Durable Object upon ACK
        this.sql.exec('DELETE FROM pending_queue WHERE id = ?', `msg:${frame.msg_id}`);
      }
      const approved = await this.isApprovedPair(attachment.userId, frame.to);
      if (!approved) return;

      await this.deliverToUser(frame.to, {
        queue_id: `ack:${frame.msg_id}:${frame.status}`,
        persist_until_ack: true,
        frame: {
          type: 'ack',
          msg_id: frame.msg_id,
          from: attachment.userId,
          to: frame.to,
          status: frame.status,
          at: frame.at,
        },
        target_user_id: frame.to,
      });
      return;
    }

    if (frame.type === 'typing') {
      const approved = await this.isApprovedPair(attachment.userId, frame.to);
      if (!approved) return;
      await this.deliverToUser(frame.to, {
        persist_until_ack: false,
        frame: {
          type: 'typing',
          from: attachment.userId,
          to: frame.to,
          is_typing: frame.is_typing,
        },
        target_user_id: frame.to,
      });
    }
  }

  async webSocketClose(ws: WebSocket): Promise<void> {
    const attachment = ws.deserializeAttachment() as WsAttachment | null;
    if (attachment?.authenticated && attachment.userId) {
      const remaining = this.getAuthenticatedSockets().filter((s) => s !== ws);
      if (remaining.length === 0) {
        const now = Math.floor(Date.now() / 1000);
        await this.env.DB.prepare('UPDATE users SET last_seen = ?, updated_at = ? WHERE id = ?')
          .bind(now, now, attachment.userId)
          .run();
        await this.broadcastPresence(attachment.userId, false, now);
      }
    }
  }

  async webSocketError(ws: WebSocket): Promise<void> {
    await this.webSocketClose(ws);
  }

  private getAuthenticatedSockets(): WebSocket[] {
    return this.ctx.getWebSockets().filter((socket) => {
      const att = socket.deserializeAttachment() as WsAttachment | null;
      return Boolean(att?.authenticated);
    });
  }

  private async flushQueue(ws: WebSocket): Promise<void> {
    const cursor = this.sql.exec<QueuedFrameRow>(
      'SELECT id, payload, created_at FROM pending_queue ORDER BY created_at ASC'
    );
    const flushedAckIds: string[] = [];
    for (const row of cursor) {
      try {
        ws.send(row.payload);
        if (row.id.startsWith('ack:')) {
          flushedAckIds.push(row.id);
        }
      } catch {
        break;
      }
    }
    for (const ackId of flushedAckIds) {
      this.sql.exec('DELETE FROM pending_queue WHERE id = ?', ackId);
    }
  }

  private sendJson(ws: WebSocket, frame: ServerWsFrame): void {
    try {
      ws.send(JSON.stringify(frame));
    } catch {
      // Ignore closed socket
    }
  }

  private async isApprovedPair(userA: string, userB: string): Promise<boolean> {
    const [low, high] = userA < userB ? [userA, userB] : [userB, userA];
    const row = await this.env.DB.prepare(
      "SELECT status FROM contact_relationships WHERE user_low_id = ? AND user_high_id = ? AND status = 'approved'"
    )
      .bind(low, high)
      .first<{ status: string }>();
    return Boolean(row);
  }

  private async deliverToUser(
    targetUserId: string,
    payload: {
      queue_id?: string;
      persist_until_ack: boolean;
      frame: ServerWsFrame;
      target_user_id: string;
    }
  ): Promise<void> {
    const stub = this.env.USER_MAILBOX.get(this.env.USER_MAILBOX.idFromName(targetUserId));
    await stub.fetch('https://mailbox/internal/deliver', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  }

  private async broadcastPresence(userId: string, online: boolean, lastSeen = Math.floor(Date.now() / 1000)): Promise<void> {
    const rows = await this.env.DB.prepare(
      `SELECT CASE WHEN user_low_id = ? THEN user_high_id ELSE user_low_id END AS peer_id
       FROM contact_relationships
       WHERE (user_low_id = ? OR user_high_id = ?) AND status = 'approved'`
    )
      .bind(userId, userId, userId)
      .all<{ peer_id: string }>();

    const frame: ServerWsFrame = {
      type: 'presence',
      user_id: userId,
      online,
      last_seen: lastSeen,
    };

    await Promise.all(
      (rows.results || []).map((r) =>
        this.deliverToUser(r.peer_id, {
          persist_until_ack: false,
          frame,
          target_user_id: r.peer_id,
        })
      )
    );
  }
}

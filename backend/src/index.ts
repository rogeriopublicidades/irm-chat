import {
  generateInviteCode,
  generateRecoveryCode,
  generateSalt,
  hashPassword,
  sha256Hex,
  signJwt,
  verifyJwt,
  verifyPassword,
} from './crypto';
import { sendRecoveryEmail } from './email';
import { ContactSummary, Env, ServerWsFrame, UserRow } from './types';
import { UserMailbox } from './user_mailbox';

export { UserMailbox };

const NICK_REGEX = /^[a-zA-Z0-9_]{3,20}$/;

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': 'Content-Type, Authorization',
      'Access-Control-Allow-Methods': 'GET, POST, PATCH, DELETE, OPTIONS',
    },
  });
}

async function authenticateRequest(request: Request, env: Env) {
  const auth = request.headers.get('Authorization') || '';
  if (!auth.startsWith('Bearer ')) return null;
  const token = auth.slice(7).trim();
  return verifyJwt(token, env.JWT_SECRET);
}

async function isUserOnline(env: Env, userId: string): Promise<boolean> {
  try {
    const stub = env.USER_MAILBOX.get(env.USER_MAILBOX.idFromName(userId));
    const resp = await stub.fetch('https://mailbox/internal/status');
    const data = (await resp.json()) as { online: boolean };
    return data.online;
  } catch {
    return false;
  }
}

async function notifyContactEvent(
  env: Env,
  targetUserId: string,
  event: 'request' | 'accepted' | 'removed',
  contact: ContactSummary
): Promise<void> {
  const stub = env.USER_MAILBOX.get(env.USER_MAILBOX.idFromName(targetUserId));
  const frame: ServerWsFrame = {
    type: 'contact_event',
    event,
    contact,
  };
  await stub.fetch('https://mailbox/internal/deliver', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      queue_id: `contact:${event}:${contact.relationship_id}:${Date.now()}`,
      persist_until_ack: false,
      frame,
      target_user_id: targetUserId,
    }),
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === 'OPTIONS') {
      return json({ ok: true }, 204);
    }

    const url = new URL(request.url);
    const path = url.pathname;

    // WebSocket Gateway -> UserMailbox Durable Object
    if (path === '/ws') {
      const tokenParam = url.searchParams.get('token');
      const authHeader = request.headers.get('Authorization');
      const bearer = authHeader?.startsWith('Bearer ') ? authHeader.slice(7).trim() : tokenParam;

      if (!bearer) {
        return json({ error: 'Token ausente para WebSocket' }, 401);
      }

      const claims = await verifyJwt(bearer, env.JWT_SECRET);
      if (!claims) {
        return json({ error: 'Token inválido' }, 401);
      }

      const stub = env.USER_MAILBOX.get(env.USER_MAILBOX.idFromName(claims.sub));
      const headers = new Headers(request.headers);
      headers.set('X-Auth-User-Id', claims.sub);
      headers.set('X-Auth-Nick', claims.nick);
      return stub.fetch(new Request('https://mailbox/ws', { headers }));
    }

    // POST /register
    if (path === '/register' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as {
        nick?: string;
        email?: string;
        password?: string;
      };
      const nick = (body.nick || '').trim();
      const email = (body.email || '').trim().toLowerCase();
      const password = body.password || '';

      if (!NICK_REGEX.test(nick)) {
        return json({ error: 'Nick inválido. Use 3-20 caracteres (letras, números ou _).' }, 400);
      }
      if (!email.includes('@') || email.length < 5) {
        return json({ error: 'E-mail inválido.' }, 400);
      }
      if (password.length < 6) {
        return json({ error: 'Senha deve ter ao menos 6 caracteres.' }, 400);
      }

      const existing = await env.DB.prepare('SELECT id FROM users WHERE nick = ? OR email = ?')
        .bind(nick, email)
        .first();
      if (existing) {
        return json({ error: 'Nick ou e-mail já cadastrado.' }, 409);
      }

      const now = Math.floor(Date.now() / 1000);
      const userId = crypto.randomUUID();
      const salt = generateSalt();
      const hash = await hashPassword(password, salt);
      const inviteCode = generateInviteCode();

      await env.DB.batch([
        env.DB.prepare(
          'INSERT INTO users (id, nick, email, password_hash, password_salt, last_seen, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)'
        ).bind(userId, nick, email, hash, salt, now, now, now),
        env.DB.prepare(
          'INSERT INTO invite_codes (code, user_id, is_active, created_at) VALUES (?, ?, 1, ?)'
        ).bind(inviteCode, userId, now),
      ]);

      const token = await signJwt({ sub: userId, nick }, env.JWT_SECRET);
      return json(
        {
          token,
          user: { id: userId, nick, email },
          invite_code: inviteCode,
        },
        201
      );
    }

    // POST /login
    if (path === '/login' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as {
        identifier?: string;
        email?: string;
        password?: string;
      };
      const identifier = (body.identifier || body.email || '').trim();
      const password = body.password || '';

      if (!identifier || !password) {
        return json({ error: 'Informe e-mail/nick e senha.' }, 400);
      }

      const user = await env.DB.prepare('SELECT * FROM users WHERE email = ? OR nick = ?')
        .bind(identifier.toLowerCase(), identifier)
        .first<UserRow>();

      if (!user || !(await verifyPassword(password, user.password_salt, user.password_hash))) {
        return json({ error: 'Credenciais inválidas.' }, 401);
      }

      const activeCodeRow = await env.DB.prepare(
        'SELECT code FROM invite_codes WHERE user_id = ? AND is_active = 1 ORDER BY created_at DESC LIMIT 1'
      )
        .bind(user.id)
        .first<{ code: string }>();

      const inviteCode = activeCodeRow?.code ?? generateInviteCode();
      if (!activeCodeRow) {
        await env.DB.prepare(
          'INSERT INTO invite_codes (code, user_id, is_active, created_at) VALUES (?, ?, 1, ?)'
        )
          .bind(inviteCode, user.id, Math.floor(Date.now() / 1000))
          .run();
      }

      const token = await signJwt({ sub: user.id, nick: user.nick }, env.JWT_SECRET);
      return json({
        token,
        user: { id: user.id, nick: user.nick, email: user.email },
        invite_code: inviteCode,
      });
    }

    // POST /recover-request
    if (path === '/recover-request' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as { email?: string };
      const email = (body.email || '').trim().toLowerCase();
      if (!email) {
        return json({ error: 'E-mail obrigatório.' }, 400);
      }

      const user = await env.DB.prepare('SELECT id, nick, email FROM users WHERE email = ?')
        .bind(email)
        .first<{ id: string; nick: string; email: string }>();

      if (user) {
        const code = generateRecoveryCode();
        const codeHash = await sha256Hex(code);
        const now = Math.floor(Date.now() / 1000);
        const expiresAt = now + 15 * 60;

        await env.DB.prepare(
          'INSERT INTO password_resets (id, user_id, code_hash, expires_at, used, created_at) VALUES (?, ?, ?, ?, 0, ?)'
        )
          .bind(crypto.randomUUID(), user.id, codeHash, expiresAt, now)
          .run();

        await sendRecoveryEmail(env, user.email, user.nick, code);
      }

      return json({
        ok: true,
        message: 'Se o e-mail estiver cadastrado, enviamos um código válido por 15 minutos.',
      });
    }

    // POST /recover-confirm
    if (path === '/recover-confirm' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as {
        email?: string;
        code?: string;
        new_password?: string;
      };
      const email = (body.email || '').trim().toLowerCase();
      const code = (body.code || '').trim().toUpperCase();
      const newPassword = body.new_password || '';

      if (!email || code.length !== 6 || newPassword.length < 6) {
        return json({ error: 'Dados inválidos. Código de 6 dígitos e senha mínima de 6 caracteres.' }, 400);
      }

      const user = await env.DB.prepare('SELECT id FROM users WHERE email = ?')
        .bind(email)
        .first<{ id: string }>();
      if (!user) {
        return json({ error: 'Código inválido ou expirado.' }, 400);
      }

      const now = Math.floor(Date.now() / 1000);
      const codeHash = await sha256Hex(code);
      const resetRow = await env.DB.prepare(
        'SELECT id FROM password_resets WHERE user_id = ? AND code_hash = ? AND used = 0 AND expires_at >= ? ORDER BY created_at DESC LIMIT 1'
      )
        .bind(user.id, codeHash, now)
        .first<{ id: string }>();

      if (!resetRow) {
        return json({ error: 'Código inválido ou expirado.' }, 400);
      }

      const salt = generateSalt();
      const passwordHash = await hashPassword(newPassword, salt);

      await env.DB.batch([
        env.DB.prepare('UPDATE users SET password_hash = ?, password_salt = ?, updated_at = ? WHERE id = ?')
          .bind(passwordHash, salt, now, user.id),
        env.DB.prepare('UPDATE password_resets SET used = 1 WHERE id = ?').bind(resetRow.id),
      ]);

      return json({ ok: true, message: 'Senha redefinida com sucesso.' });
    }

    // Authenticated Routes
    const claims = await authenticateRequest(request, env);
    if (!claims) {
      return json({ error: 'Não autorizado.' }, 401);
    }

    // GET /me
    if (path === '/me' && request.method === 'GET') {
      const user = await env.DB.prepare('SELECT id, nick, email, last_seen FROM users WHERE id = ?')
        .bind(claims.sub)
        .first<{ id: string; nick: string; email: string; last_seen: number }>();
      if (!user) return json({ error: 'Usuário não encontrado.' }, 404);

      const invite = await env.DB.prepare(
        'SELECT code FROM invite_codes WHERE user_id = ? AND is_active = 1 ORDER BY created_at DESC LIMIT 1'
      )
        .bind(claims.sub)
        .first<{ code: string }>();

      return json({ user, invite_code: invite?.code ?? null });
    }

    // PATCH /me/nick
    if (path === '/me/nick' && request.method === 'PATCH') {
      const body = (await request.json().catch(() => ({}))) as { nick?: string };
      const nick = (body.nick || '').trim();
      if (!NICK_REGEX.test(nick)) {
        return json({ error: 'Nick inválido (3-20 caracteres, sem espaços).' }, 400);
      }
      const conflict = await env.DB.prepare('SELECT id FROM users WHERE nick = ? AND id != ?')
        .bind(nick, claims.sub)
        .first();
      if (conflict) {
        return json({ error: 'Nick já está em uso.' }, 409);
      }

      const now = Math.floor(Date.now() / 1000);
      await env.DB.prepare('UPDATE users SET nick = ?, updated_at = ? WHERE id = ?')
        .bind(nick, now, claims.sub)
        .run();

      const token = await signJwt({ sub: claims.sub, nick }, env.JWT_SECRET);
      return json({ ok: true, nick, token });
    }

    // POST /me/fcm-token
    if (path === '/me/fcm-token' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as { fcm_token?: string };
      if (!body.fcm_token) return json({ error: 'Token FCM obrigatório.' }, 400);
      await env.DB.prepare('UPDATE users SET fcm_token = ?, updated_at = ? WHERE id = ?')
        .bind(body.fcm_token, Math.floor(Date.now() / 1000), claims.sub)
        .run();
      return json({ ok: true });
    }

    // GET /invites/current
    if (path === '/invites/current' && request.method === 'GET') {
      const row = await env.DB.prepare(
        'SELECT code, created_at FROM invite_codes WHERE user_id = ? AND is_active = 1 ORDER BY created_at DESC LIMIT 1'
      )
        .bind(claims.sub)
        .first<{ code: string; created_at: number }>();
      return json({ invite_code: row?.code ?? null, created_at: row?.created_at ?? 0 });
    }

    // POST /invites/regenerate
    if (path === '/invites/regenerate' && request.method === 'POST') {
      const now = Math.floor(Date.now() / 1000);
      const newCode = generateInviteCode();
      await env.DB.batch([
        env.DB.prepare('UPDATE invite_codes SET is_active = 0 WHERE user_id = ?').bind(claims.sub),
        env.DB.prepare('INSERT INTO invite_codes (code, user_id, is_active, created_at) VALUES (?, ?, 1, ?)')
          .bind(newCode, claims.sub, now),
      ]);
      return json({ invite_code: newCode, created_at: now });
    }

    // POST /invites/request
    if (path === '/invites/request' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as { code?: string };
      const code = (body.code || '').trim().toUpperCase();
      if (!code) return json({ error: 'Informe um código de convite.' }, 400);

      const invite = await env.DB.prepare(
        'SELECT user_id FROM invite_codes WHERE code = ? AND is_active = 1'
      )
        .bind(code)
        .first<{ user_id: string }>();
      if (!invite) {
        return json({ error: 'Código de convite inválido ou expirado.' }, 404);
      }
      if (invite.user_id === claims.sub) {
        return json({ error: 'Você não pode adicionar seu próprio código.' }, 400);
      }

      const targetId = invite.user_id;
      const [low, high] = claims.sub < targetId ? [claims.sub, targetId] : [targetId, claims.sub];
      const existing = await env.DB.prepare(
        'SELECT id, status FROM contact_relationships WHERE user_low_id = ? AND user_high_id = ?'
      )
        .bind(low, high)
        .first<{ id: string; status: string }>();

      if (existing) {
        if (existing.status === 'blocked') {
          return json({ error: 'Não foi possível enviar solicitação.' }, 403);
        }
        if (existing.status === 'approved') {
          return json({ error: 'Este usuário já está nos seus contatos autorizados.' }, 409);
        }
        return json({ error: 'Já existe uma solicitação pendente.' }, 409);
      }

      const relId = crypto.randomUUID();
      const now = Math.floor(Date.now() / 1000);
      await env.DB.prepare(
        `INSERT INTO contact_relationships
         (id, user_low_id, user_high_id, requester_id, recipient_id, status, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, 'pending', ?, ?)`
      )
        .bind(relId, low, high, claims.sub, targetId, now, now)
        .run();

      const requester = await env.DB.prepare('SELECT id, nick, last_seen FROM users WHERE id = ?')
        .bind(claims.sub)
        .first<{ id: string; nick: string; last_seen: number }>();

      if (requester) {
        await notifyContactEvent(env, targetId, 'request', {
          user_id: requester.id,
          nick: requester.nick,
          online: true,
          last_seen: requester.last_seen,
          status: 'pending',
          relationship_id: relId,
        });
      }

      return json({ ok: true, relationship_id: relId, status: 'pending' }, 201);
    }

    // GET /contacts
    if (path === '/contacts' && request.method === 'GET') {
      const rows = await env.DB.prepare(
        `SELECT r.id AS relationship_id, r.requester_id, r.recipient_id, r.status,
                u.id AS peer_id, u.nick AS peer_nick, u.last_seen AS peer_last_seen
         FROM contact_relationships r
         JOIN users u ON u.id = CASE WHEN r.user_low_id = ? THEN r.user_high_id ELSE r.user_low_id END
         WHERE (r.user_low_id = ? OR r.user_high_id = ?) AND r.status != 'blocked'
         ORDER BY u.nick ASC`
      )
        .bind(claims.sub, claims.sub, claims.sub)
        .all<{
          relationship_id: string;
          requester_id: string;
          recipient_id: string;
          status: 'pending' | 'approved';
          peer_id: string;
          peer_nick: string;
          peer_last_seen: number;
        }>();

      const approved: ContactSummary[] = [];
      const pendingIncoming: ContactSummary[] = [];
      const pendingOutgoing: ContactSummary[] = [];

      for (const row of rows.results || []) {
        const online = row.status === 'approved' ? await isUserOnline(env, row.peer_id) : false;
        const summary: ContactSummary = {
          user_id: row.peer_id,
          nick: row.peer_nick,
          online,
          last_seen: row.peer_last_seen,
          status: row.status,
          relationship_id: row.relationship_id,
        };
        if (row.status === 'approved') {
          approved.push(summary);
        } else if (row.recipient_id === claims.sub) {
          pendingIncoming.push(summary);
        } else {
          pendingOutgoing.push(summary);
        }
      }

      return json({
        approved,
        pending_incoming: pendingIncoming,
        pending_outgoing: pendingOutgoing,
      });
    }

    // POST /contacts/:id/accept
    const acceptMatch = path.match(/^\/contacts\/([^/]+)\/accept$/);
    if (acceptMatch && request.method === 'POST') {
      const relId = acceptMatch[1];
      const rel = await env.DB.prepare(
        'SELECT * FROM contact_relationships WHERE id = ? AND recipient_id = ? AND status = ?'
      )
        .bind(relId, claims.sub, 'pending')
        .first<{ id: string; requester_id: string; recipient_id: string }>();

      if (!rel) return json({ error: 'Solicitação não encontrada.' }, 404);

      const now = Math.floor(Date.now() / 1000);
      await env.DB.prepare("UPDATE contact_relationships SET status = 'approved', updated_at = ? WHERE id = ?")
        .bind(now, rel.id)
        .run();

      const accepter = await env.DB.prepare('SELECT id, nick, last_seen FROM users WHERE id = ?')
        .bind(claims.sub)
        .first<{ id: string; nick: string; last_seen: number }>();

      if (accepter) {
        await notifyContactEvent(env, rel.requester_id, 'accepted', {
          user_id: accepter.id,
          nick: accepter.nick,
          online: true,
          last_seen: accepter.last_seen,
          status: 'approved',
          relationship_id: rel.id,
        });
      }

      return json({ ok: true, relationship_id: rel.id, status: 'approved' });
    }

    // POST /contacts/:id/reject
    const rejectMatch = path.match(/^\/contacts\/([^/]+)\/reject$/);
    if (rejectMatch && request.method === 'POST') {
      const relId = rejectMatch[1];
      const rel = await env.DB.prepare(
        'SELECT id, requester_id FROM contact_relationships WHERE id = ? AND recipient_id = ? AND status = ?'
      )
        .bind(relId, claims.sub, 'pending')
        .first<{ id: string; requester_id: string }>();

      if (!rel) return json({ error: 'Solicitação não encontrada.' }, 404);

      await env.DB.prepare('DELETE FROM contact_relationships WHERE id = ?').bind(rel.id).run();
      return json({ ok: true });
    }

    // POST /contacts/:id/block or DELETE /contacts/:id
    const blockMatch = path.match(/^\/contacts\/([^/]+)\/block$/);
    const deleteMatch = path.match(/^\/contacts\/([^/]+)$/);
    if ((blockMatch && request.method === 'POST') || (deleteMatch && request.method === 'DELETE')) {
      const peerOrRelId = (blockMatch || deleteMatch)![1];
      const rel = await env.DB.prepare(
        `SELECT * FROM contact_relationships
         WHERE (id = ? OR user_low_id = ? OR user_high_id = ?)
           AND (user_low_id = ? OR user_high_id = ?)`
      )
        .bind(peerOrRelId, peerOrRelId, peerOrRelId, claims.sub, claims.sub)
        .first<{ id: string; user_low_id: string; user_high_id: string }>();

      if (!rel) return json({ error: 'Contato não encontrado.' }, 404);

      const peerId = rel.user_low_id === claims.sub ? rel.user_high_id : rel.user_low_id;
      const now = Math.floor(Date.now() / 1000);

      if (blockMatch) {
        await env.DB.prepare(
          "UPDATE contact_relationships SET status = 'blocked', blocked_by = ?, updated_at = ? WHERE id = ?"
        )
          .bind(claims.sub, now, rel.id)
          .run();
      } else {
        await env.DB.prepare('DELETE FROM contact_relationships WHERE id = ?').bind(rel.id).run();
      }

      await notifyContactEvent(env, peerId, 'removed', {
        user_id: claims.sub,
        nick: claims.nick,
        online: false,
        last_seen: now,
        status: 'blocked',
        relationship_id: rel.id,
      });

      return json({ ok: true });
    }

    return json({ error: 'Rota não encontrada.' }, 404);
  },
};

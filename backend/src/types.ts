export interface Env {
  DB: D1Database;
  USER_MAILBOX: DurableObjectNamespace;
  JWT_SECRET: string;
  EMAIL_PROVIDER?: string;
  EMAIL_FROM?: string;
  EMAIL_API_KEY?: string;
  FCM_PROJECT_ID?: string;
  FCM_SERVICE_ACCOUNT_JSON?: string;
}

export interface UserRow {
  id: string;
  nick: string;
  email: string;
  password_hash: string;
  password_salt: string;
  fcm_token: string | null;
  last_seen: number;
  created_at: number;
  updated_at: number;
}

export interface ContactSummary {
  user_id: string;
  nick: string;
  online: boolean;
  last_seen: number;
  status: 'approved' | 'pending' | 'blocked';
  relationship_id: string;
}

// Exact WebSocket JSON Protocol (Section 5)
export type ClientWsFrame =
  | { type: 'auth'; token: string }
  | { type: 'msg'; msg_id: string; to: string; text: string; kind: 'text' | 'action'; sent_at: number }
  | { type: 'ack'; msg_id: string; to: string; status: 'delivered' | 'read'; at: number }
  | { type: 'typing'; to: string; is_typing: boolean }
  | { type: 'ping'; ts: number };

export type ServerWsFrame =
  | { type: 'auth_ok'; user_id: string; nick: string }
  | { type: 'auth_error'; reason: string }
  | { type: 'msg'; msg_id: string; from: string; from_nick?: string; to: string; text: string; kind: 'text' | 'action'; sent_at: number }
  | { type: 'ack'; msg_id: string; from?: string; to: string; status: 'server' | 'delivered' | 'read'; at: number }
  | { type: 'typing'; from: string; to: string; is_typing: boolean }
  | { type: 'presence'; user_id: string; online: boolean; last_seen: number }
  | { type: 'contact_event'; event: 'request' | 'accepted' | 'removed'; contact: ContactSummary }
  | { type: 'pong'; ts: number }
  | { type: 'error'; code: string; message: string };

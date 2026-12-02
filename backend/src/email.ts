import { Env } from './types';

export async function sendRecoveryEmail(env: Env, toEmail: string, nick: string, code: string): Promise<void> {
  const from = env.EMAIL_FROM || 'IRM-Chat <noreply@irmchat.example.com>';
  const subject = '[IRM-Chat] Código de recuperação de senha';
  const textBody = [
    `Olá @${nick},`,
    '',
    `Seu código de recuperação de senha (válido por 15 minutos): ${code}`,
    '',
    'Se você não solicitou esta alteração, ignore esta mensagem.',
  ].join('\n');

  if (!env.EMAIL_API_KEY) {
    console.warn(`EMAIL_API_KEY não configurada; código para ${toEmail}: ${code}`);
    return;
  }

  if ((env.EMAIL_PROVIDER || 'resend') === 'mailchannels') {
    const resp = await fetch('https://api.mailchannels.net/tx/v1/send', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Api-Key': env.EMAIL_API_KEY,
      },
      body: JSON.stringify({
        personalizations: [{ to: [{ email: toEmail }] }],
        from: { email: from },
        subject,
        content: [{ type: 'text/plain', value: textBody }],
      }),
    });
    if (!resp.ok) {
      throw new Error(`Falha MailChannels: ${resp.status}`);
    }
    return;
  }

  const resp = await fetch('https://api.resend.com/emails', {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${env.EMAIL_API_KEY}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      from,
      to: [toEmail],
      subject,
      text: textBody,
    }),
  });
  if (!resp.ok) {
    throw new Error(`Falha Resend: ${resp.status}`);
  }
}

'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const os = require('node:os');
const fs = require('node:fs/promises');
const path = require('node:path');
const { generateKeyPairSync, verify } = require('node:crypto');
const { createApp, getConfig } = require('../pix-workflow/server');

async function fixture(t, mode, provider = async () => { throw new Error('API não deveria ser chamada'); }) {
  const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'pix-workflow-test-'));
  t.after(() => fs.rm(dir, { recursive: true, force: true }));
  const env = {
    PIX_MODE: mode,
    PIX_BENEFICIARY_NAME: 'Maria Silva',
    PIX_BENEFICIARY_KEY: 'maria@example.com',
    PIX_BENEFICIARY_KEY_TYPE: 'EMAIL',
    PIX_BENEFICIARY_INSTITUTION: 'Instituição Teste',
    PIX_MAX_TRANSFER_BRL: '10.00',
    PIX_MAX_MONTHLY_BRL: '20.00',
    PIX_STATE_FILE: path.join(dir, 'operations.json')
  };
  let publicKey;
  if (mode === 'live') {
    const pair = generateKeyPairSync('ed25519');
    const keyFile = path.join(dir, 'private.pem');
    await fs.writeFile(keyFile, pair.privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 });
    publicKey = pair.publicKey;
    Object.assign(env, {
      PIX_LIVE_ACK: 'YES',
      PIX_RECIPIENT_CONFIRMED: 'YES',
      MP_ACCESS_TOKEN: 'test-token',
      MP_PRIVATE_KEY_FILE: keyFile
    });
  } else if (mode === 'sandbox') {
    env.MP_TEST_ACCESS_TOKEN = 'APP_USR-test-token';
  }
  const app = createApp(getConfig(env), provider);
  const server = http.createServer(app.handler);
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise(resolve => server.close(resolve)));
  const base = `http://127.0.0.1:${server.address().port}`;
  const settings = await (await fetch(`${base}/api/config`)).json();
  async function post(route, body) {
    const response = await fetch(`${base}${route}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Pix-CSRF': settings.csrf },
      body: JSON.stringify(body)
    });
    return { status: response.status, body: await response.json() };
  }
  return { base, settings, post, env, publicKey };
}

test('a demonstração exige revisão e confirmação, sem chamar Mercado Pago', async t => {
  const app = await fixture(t, 'demo');
  const wrong = await app.post('/api/preview', {
    type: 'EMAIL', key: 'outra@example.com', amount: '1,00'
  });
  assert.equal(wrong.status, 400);
  const preview = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '1,00'
  });
  assert.equal(preview.status, 200);
  assert.equal(preview.body.recipientVerifiedByBank, false);
  assert.equal(preview.body.beneficiary.name, 'Maria Silva');
  const denied = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: false, confirmation: 'ENVIAR PIX'
  });
  assert.equal(denied.status, 400);
  const sent = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(sent.status, 200);
  assert.equal(sent.body.phase, 'simulated');
  const again = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(again.status, 400);
  const stored = JSON.parse(await fs.readFile(app.env.PIX_STATE_FILE, 'utf8'));
  assert.equal(stored.length, 1);
  assert.equal(stored[0].phase, 'simulated');
});

test('envio real assina a requisição, usa idempotência e só conclui após consulta', async t => {
  const calls = [];
  const app = await fixture(t, 'live', async (url, options) => {
    calls.push({ url, options });
    if (options.method === 'POST') {
      return new Response(JSON.stringify({
        id: 'POP123', transactions: [{ id: 'TOP456' }]
      }), { status: 202 });
    }
    return new Response(JSON.stringify({ status: 'success', status_detail: 'accredited' }), { status: 200 });
  });
  const preview = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '1.00'
  });
  assert.equal(calls.length, 0);
  const sent = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(sent.status, 200);
  assert.equal(sent.body.phase, 'pending');
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'https://api.mercadopago.com/v1/payouts');
  assert.equal(calls[0].options.headers['X-Idempotency-Key'], sent.body.id);
  assert.equal(verify(
    null,
    Buffer.from(calls[0].options.body),
    app.publicKey,
    Buffer.from(calls[0].options.headers['X-signature'], 'base64')
  ), true);
  const payload = JSON.parse(calls[0].options.body);
  assert.equal(payload.transactions[0].pix.chave, 'maria@example.com');
  assert.equal(payload.transactions[0].amount.value, 1);
  const status = await (await fetch(`${app.base}/api/status/${sent.body.id}`)).json();
  assert.equal(status.phase, 'completed');
  assert.match(status.message, /creditado no destino/);
  assert.equal(calls.length, 2);
});

test('sandbox usa token de teste e nunca apresenta o resultado como Pix real', async t => {
  const calls = [];
  const app = await fixture(t, 'sandbox', async (url, options) => {
    calls.push({ url, options });
    if (options.method === 'POST') {
      return new Response(JSON.stringify({ id: 'POPTEST', transactions: [{ id: 'TOPTEST' }] }), { status: 202 });
    }
    return new Response(JSON.stringify({ status: 'success', status_detail: 'accredited' }), { status: 200 });
  });
  const preview = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '1.00'
  });
  const realPhraseRejected = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(realPhraseRejected.status, 400);
  const sent = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR TESTE'
  });
  assert.equal(sent.status, 200);
  assert.equal(sent.body.mode, 'sandbox');
  assert.equal(sent.body.phase, 'sandbox-pending');
  const reopened = await (await fetch(`${app.base}/api/config`)).json();
  assert.equal(reopened.unresolvedOperation, sent.body.id);
  assert.match(sent.body.message, /Nenhum dinheiro real foi enviado/);
  assert.equal(calls[0].options.headers['X-test-token'], 'true');
  assert.equal(calls[0].options.headers['X-enforce-signature'], 'false');
  assert.equal(calls[0].options.headers['X-signature'], undefined);

  const status = await (await fetch(`${app.base}/api/status/${sent.body.id}`)).json();
  assert.equal(status.phase, 'sandbox-completed');
  assert.match(status.message, /Nenhum dinheiro real foi enviado/);
  assert.equal(calls[1].options.headers['X-test-token'], 'true');
  const saved = JSON.parse(await fs.readFile(app.env.PIX_STATE_FILE, 'utf8'));
  assert.equal(saved[0].mode, 'sandbox');
});

test('sandbox exige credencial de teste e modo live rejeita destinatário ainda não conferido', async () => {
  assert.throws(() => getConfig({ PIX_MODE: 'sandbox' }), /MP_TEST_ACCESS_TOKEN/);
  assert.throws(() => getConfig({ PIX_MODE: 'sandbox', MP_ACCESS_TOKEN: 'APP_USR-live-token' }), /MP_TEST_ACCESS_TOKEN/);
  const pair = generateKeyPairSync('ed25519');
  const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'pix-live-guard-'));
  try {
    const keyFile = path.join(dir, 'private.pem');
    await fs.writeFile(keyFile, pair.privateKey.export({ type: 'pkcs8', format: 'pem' }));
    assert.throws(() => getConfig({
      PIX_MODE: 'live', PIX_LIVE_ACK: 'YES', PIX_RECIPIENT_CONFIRMED: 'YES',
      PIX_BENEFICIARY_NAME: 'Maria Silva', PIX_BENEFICIARY_KEY: 'maria@example.com',
      PIX_BENEFICIARY_KEY_TYPE: 'EMAIL', PIX_BENEFICIARY_INSTITUTION: 'Banco de exemplo',
      PIX_MAX_TRANSFER_BRL: '10', PIX_MAX_MONTHLY_BRL: '20',
      MP_ACCESS_TOKEN: 'live-token', MP_PRIVATE_KEY_FILE: keyFile
    }), /dados de exemplo/);
  } finally {
    await fs.rm(dir, { recursive: true, force: true });
  }
});

test('recusa HTTP definitiva no sandbox vira falha sem bloquear uma futura correção de credencial', async t => {
  let calls = 0;
  const app = await fixture(t, 'sandbox', async () => {
    calls++;
    return new Response(JSON.stringify({ error: 'forbidden' }), { status: 403 });
  });
  const preview = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '1.00'
  });
  const sent = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR TESTE'
  });
  assert.equal(sent.body.phase, 'sandbox-failed');
  assert.match(sent.body.message, /HTTP 403\); nenhum payout foi criado/);
  assert.equal(calls, 1);
  const next = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '1.00'
  });
  assert.equal(next.status, 200);
});

test('falha de rede fica incerta e não repete o mesmo Pix', async t => {
  let calls = 0;
  const app = await fixture(t, 'live', async () => {
    calls++;
    throw new Error('conexão interrompida');
  });
  const preview = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '2,00'
  });
  const first = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(first.body.phase, 'uncertain');
  const retry = await app.post('/api/send', {
    quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
  });
  assert.equal(retry.status, 400);
  assert.equal(calls, 1);
  const blocked = await app.post('/api/preview', {
    type: 'EMAIL', key: 'maria@example.com', amount: '2,00'
  });
  assert.equal(blocked.status, 400);
  assert.match(blocked.body.error, /Pix pendente ou incerto/);
});

test('uma falha de gravação não envia o Pix nem impede as gravações seguintes', async t => {
  let calls = 0;
  const app = await fixture(t, 'live', async () => {
    calls++;
    return new Response(JSON.stringify({ id: 'payout-1', transactions: [{ id: 'tx-1' }] }), { status: 200 });
  });
  const send = async () => {
    const preview = await app.post('/api/preview', { type: 'EMAIL', key: 'maria@example.com', amount: '2,00' });
    assert.equal(preview.status, 200, preview.body.error);
    return app.post('/api/send', {
      quoteId: preview.body.quoteId, recipientChecked: true, confirmation: 'ENVIAR PIX'
    });
  };
  // Uma pasta no lugar do arquivo faz a gravação falhar.
  await fs.mkdir(app.env.PIX_STATE_FILE);
  const failed = await send();
  assert.equal(failed.status, 400);
  assert.match(failed.body.error, /Nenhum Pix foi enviado/);
  assert.equal(calls, 0);
  await fs.rmdir(app.env.PIX_STATE_FILE);
  const sent = await send();
  assert.equal(sent.body.phase, 'pending');
  assert.equal(calls, 1);
  const saved = JSON.parse(await fs.readFile(app.env.PIX_STATE_FILE, 'utf8'));
  assert.deepEqual(saved.map(item => item.phase), ['pending']);
});

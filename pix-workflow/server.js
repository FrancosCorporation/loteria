'use strict';

const http = require('node:http');
const { randomUUID, randomBytes, createPrivateKey, sign } = require('node:crypto');
const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');

const ROOT = __dirname;
const PUBLIC = path.join(ROOT, 'public');
const STATE_FILE = path.join(ROOT, 'state', 'operations.json');
const PORT = Number(process.env.PIX_PORT || 8787);
const TYPES = new Set(['CPF', 'CNPJ', 'EMAIL', 'PHONE', 'EVP']);

function cents(value) {
  const match = String(value ?? '').trim().match(/^(\d{1,7})(?:[.,](\d{1,2}))?$/);
  if (!match) throw new Error('Informe um valor válido com até duas casas decimais.');
  const number = Number(match[1]) * 100 + Number((match[2] || '').padEnd(2, '0'));
  if (!Number.isSafeInteger(number) || number <= 0) throw new Error('O valor deve ser maior que zero.');
  return number;
}

function normalizeKey(key, type) {
  const value = String(key ?? '').trim();
  if (type === 'CPF' || type === 'CNPJ' || type === 'PHONE') return value.replace(/\D/g, '');
  if (type === 'EMAIL') return value.toLowerCase();
  return value.toLowerCase();
}

function validKey(key, type) {
  if (type === 'CPF') return /^\d{11}$/.test(key);
  if (type === 'CNPJ') return /^\d{14}$/.test(key);
  if (type === 'PHONE') return /^\d{11}$/.test(key);
  if (type === 'EMAIL') return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(key);
  if (type === 'EVP') return /^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(key);
  return false;
}

function getConfig(env = process.env) {
  const mode = env.PIX_MODE || 'demo';
  if (!['demo', 'sandbox', 'live'].includes(mode)) throw new Error('PIX_MODE deve ser demo, sandbox ou live.');
  const type = String(env.PIX_BENEFICIARY_KEY_TYPE || 'EMAIL').toUpperCase();
  if (!TYPES.has(type)) throw new Error('Tipo de chave Pix não suportado.');
  const key = normalizeKey(env.PIX_BENEFICIARY_KEY || 'destinatario@exemplo.com', type);
  if (!validKey(key, type)) throw new Error('PIX_BENEFICIARY_KEY inválida para o tipo informado.');
  const config = {
    mode,
    beneficiary: {
      name: String(env.PIX_BENEFICIARY_NAME || 'Destinatário de exemplo').trim(),
      institution: String(env.PIX_BENEFICIARY_INSTITUTION || 'Instituição não informada').trim(),
      key,
      type
    },
    maxTransfer: cents(env.PIX_MAX_TRANSFER_BRL || '100'),
    maxMonthly: cents(env.PIX_MAX_MONTHLY_BRL || '200'),
    accessToken: mode === 'sandbox' ? env.MP_TEST_ACCESS_TOKEN || ''
      : mode === 'live' ? env.MP_ACCESS_TOKEN || '' : '',
    privateKeyFile: env.MP_PRIVATE_KEY_FILE || '',
    stateFile: env.PIX_STATE_FILE || STATE_FILE
  };
  if (config.maxMonthly < config.maxTransfer) throw new Error('O limite mensal deve ser maior ou igual ao limite por Pix.');
  if (mode === 'sandbox' && !config.accessToken) {
    throw new Error('Informe MP_TEST_ACCESS_TOKEN do ambiente Teste no modo sandbox.');
  }
  if (mode === 'live') {
    if (env.PIX_LIVE_ACK !== 'YES' || env.PIX_RECIPIENT_CONFIRMED !== 'YES') {
      throw new Error('Confirme PIX_LIVE_ACK e PIX_RECIPIENT_CONFIRMED antes do modo live.');
    }
    if (!env.PIX_BENEFICIARY_NAME || !env.PIX_BENEFICIARY_KEY ||
        !env.PIX_BENEFICIARY_INSTITUTION || !env.PIX_MAX_TRANSFER_BRL || !env.PIX_MAX_MONTHLY_BRL ||
        !config.accessToken || !config.privateKeyFile) {
      throw new Error('Beneficiário, instituição, limites, Access Token e chave privada são obrigatórios no modo live.');
    }
    if (key.endsWith('@exemplo.com') || /(?:exemplo|conferido|pendente|destinat[aá]rio)/i.test(config.beneficiary.name)
        || /(?:exemplo|conferido|pendente)/i.test(config.beneficiary.institution)) {
      throw new Error('Substitua os dados de exemplo do beneficiário antes de ativar o modo live.');
    }
    config.privateKey = createPrivateKey(fs.readFileSync(config.privateKeyFile));
    if (config.privateKey.asymmetricKeyType !== 'ed25519') throw new Error('A chave privada precisa ser Ed25519.');
  }
  return config;
}

function classify(status, detail) {
  if (status === 'success' && detail === 'accredited') return 'completed';
  if (status === 'refunded') return 'returned';
  if (['rejected', 'error', 'canceled'].includes(status)) return 'failed';
  return 'pending';
}

function isDefinitiveRejection(error) {
  return [400, 401, 403, 404, 405, 422, 429].includes(error.httpStatus);
}

function saoPauloMonth(date) {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Sao_Paulo', year: 'numeric', month: '2-digit'
  }).format(new Date(date)).slice(0, 7);
}

function createApp(config, fetchImpl = fetch) {
  const quotes = new Map();
  const operations = new Map();
  const csrf = randomBytes(24).toString('hex');
  let saveQueue = Promise.resolve();

  if (fs.existsSync(config.stateFile)) {
    const saved = JSON.parse(fs.readFileSync(config.stateFile, 'utf8'));
    for (const item of saved) {
      if (item.phase === 'requesting' && item.mode !== 'demo') {
        item.phase = item.mode === 'sandbox' ? 'sandbox-uncertain' : 'uncertain';
        item.message = 'O servidor foi interrompido durante o envio. Confira a operação no Mercado Pago.';
      }
      operations.set(item.id, item);
    }
  }

  function save() {
    const snapshot = JSON.stringify([...operations.values()], null, 2);
    // Uma gravação que falhou não pode travar as próximas.
    saveQueue = saveQueue.catch(() => {}).then(async () => {
      const dir = path.dirname(config.stateFile);
      await fsp.mkdir(dir, { recursive: true, mode: 0o700 });
      const temp = `${config.stateFile}.${randomUUID()}.tmp`;
      await fsp.writeFile(temp, snapshot, { mode: 0o600 });
      await fsp.rename(temp, config.stateFile);
    });
    return saveQueue;
  }

  function monthSpent() {
    const month = saoPauloMonth(Date.now());
    return [...operations.values()]
      .filter(item => (item.mode ?? 'live') === 'live' && saoPauloMonth(item.createdAt) === month
        && !['failed', 'simulated'].includes(item.phase))
      .reduce((total, item) => total + item.amountCents, 0);
  }

  function unresolvedTransfer() {
    return [...operations.values()].find(item =>
      config.mode !== 'demo' && (item.mode ?? 'live') === config.mode && ['requesting', 'pending', 'uncertain', 'sandbox-pending', 'sandbox-uncertain'].includes(item.phase));
  }

  async function providerRequest(endpoint, options = {}) {
    const response = await fetchImpl(`https://api.mercadopago.com${endpoint}`, {
      ...options,
      headers: {
        Authorization: `Bearer ${config.accessToken}`,
        'X-test-token': config.mode === 'sandbox' ? 'true' : 'false',
        ...(options.headers || {})
      },
      signal: AbortSignal.timeout(15000)
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
      const error = new Error(`Mercado Pago respondeu HTTP ${response.status}${body.error ? ` (${body.error})` : ''}.`);
      error.httpStatus = response.status;
      throw error;
    }
    return body;
  }

  async function submitToProvider(item) {
    const payload = {
      external_reference: item.id.replace(/-/g, '').slice(0, 32),
      description: 'Pix autorizado pelo titular',
      transactions: [{
        external_reference: item.id.replace(/-/g, '').slice(0, 32),
        description: 'Transferencia Pix',
        type: 'pix',
        pix: { type: item.type, chave: item.key },
        amount: { currency: 'BRL', value: item.amountCents / 100 }
      }]
    };
    const body = JSON.stringify(payload);
    const headers = {
      'Content-Type': 'application/json',
      'X-Idempotency-Key': item.id,
      'X-enforce-signature': config.mode === 'live' ? 'true' : 'false',
      'X-test-token': config.mode === 'sandbox' ? 'true' : 'false'
    };
    if (config.mode === 'live') {
      headers['X-signature'] = sign(null, Buffer.from(body), config.privateKey).toString('base64');
    }
    return providerRequest('/v1/payouts', {
      method: 'POST',
      headers,
      body
    });
  }

  async function updateStatus(item) {
    if (!['pending', 'sandbox-pending'].includes(item.phase) || !item.payoutId || !item.transactionId) return item;
    if ((item.mode || 'live') !== config.mode) {
      item.message = `Esta operação pertence ao modo ${item.mode || 'live'}; reinicie o servidor nesse modo para consultar.`;
      return item;
    }
    const id = encodeURIComponent(item.payoutId);
    const tx = encodeURIComponent(item.transactionId);
    const data = await providerRequest(`/v1/payouts/${id}/transactions/${tx}`);
    item.providerStatus = data.status || null;
    item.providerDetail = data.status_detail || null;
    const result = classify(item.providerStatus, item.providerDetail);
    item.phase = item.mode === 'sandbox' ? `sandbox-${result}` : result;
    const messages = {
      completed: 'O Mercado Pago informou que o valor foi creditado no destino.',
      returned: 'O Mercado Pago informou que o Pix foi devolvido.',
      failed: 'O Mercado Pago informou que o Pix não foi concluído. Confira o motivo no painel antes de tentar novamente.',
      pending: 'A transação continua em processamento no Mercado Pago.'
    };
    item.message = item.mode === 'sandbox'
      ? `Teste no sandbox: ${messages[result]} Nenhum dinheiro real foi enviado.`
      : messages[result];
    item.updatedAt = new Date().toISOString();
    await save();
    return item;
  }

  function publicItem(item) {
    return {
      id: item.id,
      mode: item.mode || 'live',
      phase: item.phase,
      amountCents: item.amountCents,
      name: item.name,
      institution: item.institution,
      key: item.key,
      type: item.type,
      createdAt: item.createdAt,
      payoutId: item.payoutId || null,
      transactionId: item.transactionId || null,
      providerStatus: item.providerStatus || null,
      providerDetail: item.providerDetail || null,
      message: item.message || null
    };
  }

  function json(res, status, body) {
    res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
    res.end(JSON.stringify(body));
  }

  async function readJson(req) {
    let raw = '';
    for await (const chunk of req) {
      raw += chunk;
      if (raw.length > 10000) throw new Error('Requisição muito grande.');
    }
    return JSON.parse(raw || '{}');
  }

  async function handler(req, res) {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader('Content-Security-Policy', "default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; frame-ancestors 'none'; form-action 'self'");
    if (req.headers.host !== `127.0.0.1:${req.socket.localPort}`) {
      return json(res, 403, { error: 'Acesse apenas pelo endereço local 127.0.0.1.' });
    }
    const url = new URL(req.url, 'http://127.0.0.1');
    try {
      if (req.method === 'GET' && ['/','/app.js','/style.css'].includes(url.pathname)) {
        const file = url.pathname === '/' ? 'index.html' : url.pathname.slice(1);
        const mime = file.endsWith('.html') ? 'text/html' : file.endsWith('.js') ? 'text/javascript' : 'text/css';
        res.writeHead(200, { 'Content-Type': `${mime}; charset=utf-8`, 'Cache-Control': 'no-store' });
        fs.createReadStream(path.join(PUBLIC, file)).pipe(res);
        return;
      }
      if (req.method === 'GET' && url.pathname === '/api/config') {
        json(res, 200, {
          mode: config.mode,
          beneficiary: config.beneficiary,
          maxTransferCents: config.maxTransfer,
          maxMonthlyCents: config.maxMonthly,
          spentThisMonthCents: monthSpent(),
          unresolvedOperation: unresolvedTransfer()?.id ?? null,
          csrf,
          recipientSource: 'Cadastro local. Confira o titular no aplicativo do Mercado Pago.'
        });
        return;
      }
      if (req.method === 'GET' && url.pathname.startsWith('/api/status/')) {
        const item = operations.get(url.pathname.split('/').pop());
        if (!item) return json(res, 404, { error: 'Operação não encontrada.' });
        try { await updateStatus(item); }
        catch (error) { item.message = `Não foi possível atualizar o status: ${error.message}`; }
        return json(res, 200, publicItem(item));
      }
      if (req.method === 'POST' && ['/api/preview','/api/send'].includes(url.pathname)) {
        const origin = req.headers.origin;
        if ((origin && origin !== `http://127.0.0.1:${req.socket.localPort}`) ||
            req.headers['x-pix-csrf'] !== csrf ||
            !String(req.headers['content-type'] || '').startsWith('application/json')) {
          return json(res, 403, { error: 'Requisição local inválida.' });
        }
        const data = await readJson(req);
        if (url.pathname === '/api/preview') {
          if (unresolvedTransfer()) {
            throw new Error('Há um Pix pendente ou incerto. Consulte o resultado antes de preparar outro.');
          }
          const type = String(data.type || '').toUpperCase();
          const key = normalizeKey(data.key, type);
          const amountCents = cents(data.amount);
          if (type !== config.beneficiary.type || key !== config.beneficiary.key) {
            throw new Error('A chave não corresponde ao destinatário fixo autorizado.');
          }
          if (amountCents > config.maxTransfer || amountCents + monthSpent() > config.maxMonthly) {
            throw new Error('O valor ultrapassa o limite por Pix ou o limite mensal.');
          }
          const id = randomUUID();
          quotes.set(id, { key, type, amountCents, createdAt: Date.now() });
          return json(res, 200, {
            quoteId: id,
            expiresAt: new Date(Date.now() + 5 * 60_000).toISOString(),
            amountCents,
            beneficiary: config.beneficiary,
            recipientVerifiedByBank: false,
            mode: config.mode
          });
        }
        const confirmationPhrase = config.mode === 'sandbox' ? 'ENVIAR TESTE' : 'ENVIAR PIX';
        if (data.confirmation !== confirmationPhrase || data.recipientChecked !== true) {
          throw new Error(`Revise os dados e digite ${confirmationPhrase} para confirmar.`);
        }
        const quote = quotes.get(data.quoteId);
        if (!quote || Date.now() - quote.createdAt > 5 * 60_000) {
          throw new Error('Prévia expirada. Revise os dados novamente.');
        }
        quotes.delete(data.quoteId);
        if (unresolvedTransfer()) {
          throw new Error('Há um Pix pendente ou incerto. Consulte o resultado antes de enviar outro.');
        }
        if (quote.amountCents + monthSpent() > config.maxMonthly) {
          throw new Error('O limite mensal foi alcançado.');
        }
        const item = {
          id: randomUUID(),
          phase: 'requesting',
          amountCents: quote.amountCents,
          key: quote.key,
          type: quote.type,
          name: config.beneficiary.name,
          institution: config.beneficiary.institution,
          mode: config.mode,
          createdAt: new Date().toISOString()
        };
        operations.set(item.id, item);
        try {
          await save();
        } catch {
          operations.delete(item.id);
          throw new Error('Não foi possível gravar o registro local. Nenhum Pix foi enviado.');
        }
        if (config.mode === 'demo') {
          item.phase = 'simulated';
          item.message = 'Simulação concluída. Nenhum Pix foi enviado.';
        } else {
          try {
            const result = await submitToProvider(item);
            item.payoutId = result.id || null;
            item.transactionId = result.transactions?.[0]?.id || null;
            const pending = item.payoutId && item.transactionId;
            item.phase = pending ? (config.mode === 'sandbox' ? 'sandbox-pending' : 'pending')
              : (config.mode === 'sandbox' ? 'sandbox-uncertain' : 'uncertain');
            item.message = config.mode === 'sandbox'
              ? (pending
                ? 'Pedido aceito pelo sandbox. Nenhum dinheiro real foi enviado.'
                : 'Resposta do sandbox sem IDs de acompanhamento. Nenhum dinheiro real foi enviado.')
              : (pending
                ? 'Pedido aceito. Aguardando confirmação do crédito.'
                : 'Resposta sem IDs de acompanhamento. Confira no Mercado Pago antes de tentar novamente.');
          } catch (error) {
            if (isDefinitiveRejection(error)) {
              item.phase = config.mode === 'sandbox' ? 'sandbox-failed' : 'failed';
              item.message = config.mode === 'sandbox'
                ? `Sandbox rejeitou a solicitação (HTTP ${error.httpStatus}); nenhum payout foi criado e nenhum dinheiro real foi enviado. Verifique credenciais e permissões.`
                : `Mercado Pago rejeitou a solicitação (HTTP ${error.httpStatus}); nenhum payout foi criado. Verifique credenciais e permissões.`;
            } else {
              item.phase = config.mode === 'sandbox' ? 'sandbox-uncertain' : 'uncertain';
              item.message = config.mode === 'sandbox'
                ? `Resultado incerto no sandbox: ${error.message} Nenhum dinheiro real foi enviado.`
                : `Envio com resultado incerto: ${error.message} Confira no Mercado Pago antes de tentar novamente.`;
            }
          }
        }
        item.updatedAt = new Date().toISOString();
        try {
          await save();
        } catch {
          item.phase = 'uncertain';
          item.message = 'A solicitação pode ter sido enviada, mas o registro local falhou. Confira no Mercado Pago antes de tentar novamente.';
          return json(res, 500, publicItem(item));
        }
        return json(res, 200, publicItem(item));
      }
      json(res, 404, { error: 'Não encontrado.' });
    } catch (error) {
      json(res, 400, { error: error.message || 'Erro na solicitação.' });
    }
  }
  return { handler, operations };
}

if (require.main === module) {
  try {
    const config = getConfig();
    http.createServer(createApp(config).handler).listen(PORT, '127.0.0.1', () => {
      console.log(`Pix local em http://127.0.0.1:${PORT} | modo ${config.mode}`);
    });
  } catch (error) {
    console.error(`Não foi possível iniciar: ${error.message}`);
    process.exitCode = 1;
  }
}

module.exports = { createApp, getConfig, cents, normalizeKey, classify };

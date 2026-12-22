'use strict';

const el = id => document.getElementById(id);
const brl = cents => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(cents / 100);
let settings;
let quote;
let operation;
let timer;

function show(section) {
  for (const id of ['entry', 'review', 'result']) el(id).classList.toggle('hidden', id !== section);
  for (const [index, id] of ['step1', 'step2', 'step3'].entries()) {
    el(id).classList.toggle('active', ['entry', 'review', 'result'].indexOf(section) === index);
  }
  el('error').classList.add('hidden');
}

function error(message) {
  el('error').textContent = message;
  el('error').classList.remove('hidden');
}

async function request(path, method = 'GET', body) {
  const response = await fetch(path, {
    method,
    headers: method === 'POST'
      ? { 'Content-Type': 'application/json', 'X-Pix-CSRF': settings.csrf }
      : {},
    body: body ? JSON.stringify(body) : undefined
  });
  const data = await response.json();
  if (!response.ok) throw new Error(data.error || `Erro HTTP ${response.status}`);
  return data;
}

function renderResult(item) {
  operation = item;
  const names = {
    simulated: 'Simulação concluída',
    requesting: 'Enviando solicitação',
    pending: 'Aguardando confirmação',
    completed: 'Pix creditado no destino',
    failed: 'Pix não concluído',
    returned: 'Pix devolvido',
    uncertain: 'Resultado incerto',
    'sandbox-pending': 'Teste aguardando confirmação',
    'sandbox-completed': 'Teste concluído no sandbox',
    'sandbox-failed': 'Teste não concluído no sandbox',
    'sandbox-returned': 'Teste devolvido no sandbox',
    'sandbox-uncertain': 'Resultado incerto no sandbox'
  };
  el('result-state').textContent = names[item.phase] || 'Status em análise';
  el('result-state').dataset.phase = item.phase;
  el('result-message').textContent = item.message || (
    item.phase === 'completed'
      ? 'O Mercado Pago informou que o valor foi creditado no destino.'
      : 'Consulte novamente para verificar o status.'
  );
  el('result-name').textContent = item.name;
  el('result-amount').textContent = brl(item.amountCents);
  el('result-id').textContent = item.id;
  el('result-payout').textContent = item.payoutId || 'Ainda não disponível';
  const refreshable = ['pending', 'sandbox-pending'].includes(item.phase) && item.payoutId && item.transactionId;
  const unresolved = ['requesting', 'pending', 'uncertain', 'sandbox-pending', 'sandbox-uncertain'].includes(item.phase);
  el('refresh').classList.toggle('hidden', !refreshable);
  el('new').classList.toggle('hidden', unresolved);
  show('result');
  clearTimeout(timer);
  if (refreshable || item.phase === 'requesting') {
    timer = setTimeout(refresh, 5000);
  }
}

async function refresh() {
  if (!operation) return;
  try {
    renderResult(await request(`/api/status/${encodeURIComponent(operation.id)}`));
  } catch (cause) {
    error(cause.message);
  }
}

async function start() {
  try {
    settings = await request('/api/config');
    el('mode').textContent = {
      demo: 'MODO DEMONSTRAÇÃO',
      sandbox: 'AMBIENTE DE TESTE',
      live: 'MODO REAL'
    }[settings.mode];
    el('mode').classList.toggle('live', settings.mode === 'live');
    el('mode').classList.toggle('sandbox', settings.mode === 'sandbox');
    if (settings.unresolvedOperation) {
      renderResult(await request(`/api/status/${encodeURIComponent(settings.unresolvedOperation)}`));
    }
    el('type').value = settings.beneficiary.type;
    el('key').value = settings.beneficiary.key;
    el('limits').textContent =
      `Limite por Pix: ${brl(settings.maxTransferCents)} · Limite mensal: ${brl(settings.maxMonthlyCents)}`;
  } catch (cause) {
    error(`Não foi possível carregar a configuração: ${cause.message}`);
  }
}

el('entry-form').addEventListener('submit', async event => {
  event.preventDefault();
  try {
    quote = await request('/api/preview', 'POST', {
      type: el('type').value,
      key: el('key').value,
      amount: el('amount').value
    });
    el('review-amount').textContent = brl(quote.amountCents);
    el('review-name').textContent = quote.beneficiary.name;
    el('review-institution').textContent = quote.beneficiary.institution;
    el('review-key').textContent = quote.beneficiary.key;
    el('expiry').textContent = 'Esta revisão vale por 5 minutos.';
    const sandbox = quote.mode === 'sandbox';
    el('notice-title').textContent = sandbox ? 'Ambiente de teste' : 'Atenção';
    el('notice-copy').textContent = sandbox
      ? 'Esta solicitação será enviada ao sandbox do Mercado Pago com X-test-token: true. Nenhum dinheiro real será movimentado.'
      : 'Nome e instituição vêm do seu cadastro local. A API Payouts não confirmou a titularidade dessa chave. Confira esses dados no aplicativo do Mercado Pago antes de enviar.';
    el('recipient-checked-copy').textContent = sandbox
      ? 'Confirmo que esta é uma solicitação de teste, sem movimentação de dinheiro real.'
      : 'Conferi a chave e o nome do destinatário no aplicativo do Mercado Pago.';
    el('confirmation-label').textContent = sandbox
      ? 'Digite ENVIAR TESTE para confirmar'
      : 'Digite ENVIAR PIX para autorizar';
    el('recipient-checked').checked = false;
    el('confirmation').value = '';
    show('review');
  } catch (cause) { error(cause.message); }
});

el('back').addEventListener('click', () => { quote = null; show('entry'); });
el('send').addEventListener('click', async () => {
  if (!quote) return error('Faça uma nova revisão.');
  el('send').disabled = true;
  try {
    const item = await request('/api/send', 'POST', {
      quoteId: quote.quoteId,
      recipientChecked: el('recipient-checked').checked,
      confirmation: el('confirmation').value.trim()
    });
    quote = null;
    renderResult(item);
  } catch (cause) { error(cause.message); }
  finally { el('send').disabled = false; }
});
el('refresh').addEventListener('click', refresh);
el('new').addEventListener('click', async () => {
  clearTimeout(timer);
  operation = null;
  quote = null;
  el('amount').value = '';
  show('entry');
  await start();
});

start();

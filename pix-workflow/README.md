# Pix local com Mercado Pago Payouts

Página local para preparar, revisar e enviar **um Pix para um destinatário fixo**. O agente pode abrir a página, mas cada envio exige confirmação humana nela. A credencial do Mercado Pago fica somente no servidor Node.

## Iniciar a demonstração

1. Copie `.env.example` para `.env` e preencha nome, chave e instituição do destinatário.
2. Execute `npm run pix` na raiz do repositório.
3. Abra `http://127.0.0.1:8787`.

Em `PIX_MODE=demo`, a página percorre a revisão e mostra uma **simulação local**. Nenhuma chamada ao Mercado Pago ou transferência é feita.

## Validar com o sandbox do Mercado Pago

Use a credencial **do ambiente Teste** da aplicação Payouts, dados fictícios e `PIX_MODE=sandbox` com `MP_TEST_ACCESS_TOKEN`. Confira o seletor de ambiente no painel: o prefixo do token de teste pode ser igual ao de produção. O servidor envia `X-test-token: true`, ignora `MP_ACCESS_TOKEN` e não usa a chave privada de produção. O status retornado é sempre apresentado como teste; nenhum resultado do sandbox é descrito como crédito real.

Os testes automatizados usam um provedor HTTP simulado e verificam assinatura, idempotência, limites, confirmação humana e tratamento de respostas incertas. Eles não substituem uma validação manual com credencial de sandbox.

## Antes do primeiro Pix real

1. Confira a chave no aplicativo do Mercado Pago e anote o **nome e a instituição que o aplicativo mostra**. A API pública de Payouts não documenta consulta prévia ao titular; o nome configurado nesta página é um cadastro local, não uma verificação bancária.
2. Confirme com o Mercado Pago que sua conta CPF pode usar Payouts em produção para Pix a terceiros e qual tarifa se aplica. O envio grátis pelo app não prova gratuidade no produto Payouts.
3. Crie uma aplicação Payouts, ative as credenciais de produção e registre sua chave pública Ed25519 com a equipe de Integrações do Mercado Pago. Essa chave de assinatura é diferente da Public Key exibida no painel de credenciais do Mercado Pago. Mantenha a chave privada fora deste repositório.
4. Defina no `.env` `PIX_MODE=live`, `PIX_LIVE_ACK=YES`, `PIX_RECIPIENT_CONFIRMED=YES`, `MP_ACCESS_TOKEN`, `MP_PRIVATE_KEY_FILE` e limites conservadores.

O modo real continua bloqueado até que a conta esteja habilitada para Payouts, a chave pública Ed25519 esteja registrada e o titular e a instituição do destinatário tenham sido conferidos. O e-mail informado está no `.env` local para o sandbox; a titularidade não foi confirmada e nenhuma transferência real foi feita.

Para gerar o par de chaves:

```sh
openssl genpkey -algorithm ed25519 -out /caminho/seguro/mpprivate.pem
openssl pkey -in /caminho/seguro/mpprivate.pem -pubout -out /caminho/seguro/mppublic.pem
```

Envie **somente a chave pública** ao Mercado Pago. A documentação de produção exige assinatura Ed25519 no header `X-signature`; a aplicação assina a requisição com a chave privada no servidor.

O servidor escuta apenas em `127.0.0.1`. Não o publique na rede. Em caso de resposta incerta da API, ele **não repete o envio**. Confira a operação no Mercado Pago antes de qualquer nova tentativa.

Um `202` da API significa que o pedido foi aceito para processamento. A página só mostra “Pix creditado” após a consulta da transação retornar `success/accredited`.

## Referências

- [Payouts](https://www.mercadopago.com.br/developers/pt/docs/payouts/overview)
- [Criar transferência Pix](https://www.mercadopago.com.br/developers/pt/docs/payouts/integration-configuration/money-transfers)
- [Consultar transação](https://www.mercadopago.com.br/developers/pt/reference/online-payments/payouts/get-transaction-information/get)
- [Produção e assinatura](https://www.mercadopago.com.br/developers/pt/docs/payouts/go-to-production)

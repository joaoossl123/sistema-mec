/**
 * Teste de fumaça ponta-a-ponta da API do Sistema Mec.
 * Suba o servidor (npm start) em outro terminal e rode:  npm run smoke
 *
 * Exercita: login -> cliente -> veículo -> OS -> serviço -> peça ->
 *           vistoria (entrada) -> enviar aprovação -> cliente aprova (link público)
 *           -> confere status -> dashboard.
 */
const BASE = process.env.BASE || 'http://localhost:3000';
const EMAIL = process.env.ADMIN_EMAIL || 'admin@oficina.com';
const SENHA = process.env.ADMIN_SENHA || '123456';

let token = '';

async function api(method, path, body, auth = true) {
  const headers = { 'Content-Type': 'application/json' };
  if (auth && token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!res.ok) throw new Error(`${method} ${path} -> ${res.status}: ${data && data.error ? data.error : text}`);
  return data;
}

function ok(msg) { console.log(`  \u2714 ${msg}`); }

(async () => {
  console.log(`\nTestando API em ${BASE}\n`);

  const health = await api('GET', '/api/health', null, false);
  ok(`health: ${health.ok}`);

  const login = await api('POST', '/api/auth/login', { email: EMAIL, senha: SENHA }, false);
  token = login.token;
  ok(`login como ${login.user.email}`);

  const cli = await api('POST', '/api/clientes', {
    nome: 'Cliente Teste', telefone: '11999990000', email: 'teste@cli.com', observacao: 'smoke',
  });
  ok(`cliente criado #${cli.id}`);

  const vei = await api('POST', '/api/veiculos', {
    cliente_id: cli.id, marca: 'VW', modelo: 'Gol', placa: 'ABC1D23', ano: '2018', cor: 'Prata',
  });
  ok(`veículo criado #${vei.id}`);

  let os = await api('POST', '/api/ordens', {
    cliente_id: cli.id, veiculo_id: vei.id, descricao: 'Barulho na suspensão',
  });
  ok(`OS criada #${os.id}`);

  os = await api('POST', `/api/ordens/${os.id}/servicos`, { descricao: 'Troca de amortecedor', valor: 350 });
  os = await api('POST', `/api/ordens/${os.id}/pecas`, { descricao: 'Amortecedor diant.', quantidade: 2, valor: 220 });
  ok(`serviços+peças adicionados, total = R$ ${os.valor_total}`);
  if (Number(os.valor_total) !== 350 + 2 * 220) throw new Error('Total calculado errado!');
  ok('total calculado corretamente (350 + 2*220 = 790)');

  const vist = await api('POST', '/api/vistorias', {
    os_id: os.id, veiculo_id: vei.id, tipo: 'ENTRADA',
    quilometragem: '84500', nivel_combustivel: '1/2', responsavel: 'Admin',
    observacoes: 'Risco na porta dianteira',
    itens: [
      { item: 'Lataria / Pintura', estado: 'AVARIA', observacao: 'Risco na porta' },
      { item: 'Pneus / Estepe', estado: 'OK', observacao: '' },
    ],
  });
  ok(`vistoria de entrada criada #${vist.id} com ${vist.itens.length} itens`);

  const envio = await api('POST', `/api/ordens/${os.id}/aprovacao/enviar`, {});
  ok(`link de aprovação gerado: ${envio.link}`);
  const tk = envio.token;

  const pub = await api('GET', `/api/publico/aprovacao/${tk}`, null, false);
  ok(`cliente vê orçamento: ${pub.os.marca} ${pub.os.modelo}, total R$ ${pub.os.valor_total}`);
  ok(`itens disponíveis: ${pub.servicos.length} serviço(s), ${pub.pecas.length} peça(s)`);

  // Cliente APROVA apenas o serviço (R$ 350) e REMOVE a peça (2x220 = 440).
  const servId = pub.servicos[0].id;
  await api('POST', `/api/publico/aprovacao/${tk}`, {
    decisao: 'APROVAR',
    observacao: 'Só o amortecedor por enquanto',
    servicos_aprovados: [servId],
    pecas_aprovados: [],
  }, false);
  ok('cliente aprovou SOMENTE o serviço (removeu a peça)');

  const osFinal = await api('GET', `/api/ordens/${os.id}`);
  if (osFinal.aprovacao_status !== 'APROVADA') throw new Error('Status de aprovação não atualizou!');
  if (Number(osFinal.valor_total) !== 350) throw new Error(`Total após seleção deveria ser 350, veio ${osFinal.valor_total}`);
  const pecaRemovida = osFinal.pecas.find((p) => p.aprovado == 0);
  if (!pecaRemovida) throw new Error('A peça removida pelo cliente não ficou marcada como aprovado=0');
  ok(`total recalculado só com o aprovado: R$ ${osFinal.valor_total} (peça removida marcada corretamente)`);
  ok(`status da OS = ${osFinal.status} / aprovação = ${osFinal.aprovacao_status}`);

  const dash = await api('GET', '/api/gestao/dashboard');
  ok(`dashboard: ${dash.osAbertas.qtd} OS abertas, ${dash.totalVistorias} vistorias, ${dash.totalClientes} clientes`);

  console.log('\n\u2705 TUDO OK — o sistema está rodando e integrado!\n');
})().catch((e) => {
  console.error(`\n\u274c FALHOU: ${e.message}\n`);
  process.exit(1);
});

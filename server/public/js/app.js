/* ============================================================
   Sistema Mec — App Web (SPA em JS puro)
   ============================================================ */
if (!UI.requireAuth()) throw new Error('sem sessão');

const view = document.getElementById('view');
const backdrop = document.getElementById('modal-backdrop');
const modalTitle = document.getElementById('modal-title');
const modalBody = document.getElementById('modal-body');
const modalFoot = document.getElementById('modal-foot');

document.getElementById('user-name').textContent = API.getUser().nome || API.getUser().email || 'Usuário';
document.getElementById('btn-logout').onclick = () => API.logout();
document.getElementById('modal-close').onclick = closeModal;
backdrop.onclick = (e) => { if (e.target === backdrop) closeModal(); };

/* ---------- Modal helpers ---------- */
function openModal(title, bodyHtml, footButtons) {
  modalTitle.textContent = title;
  modalBody.innerHTML = bodyHtml;
  modalFoot.innerHTML = '';
  (footButtons || []).forEach((b) => {
    const btn = document.createElement('button');
    btn.className = `btn ${b.class || ''}`;
    btn.textContent = b.label;
    btn.onclick = b.onClick;
    modalFoot.appendChild(btn);
  });
  backdrop.classList.add('open');
}
function closeModal() { backdrop.classList.remove('open'); }

function confirmar(msg, onYes) {
  openModal('Confirmar', `<p>${UI.esc(msg)}</p>`, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Confirmar', class: 'danger', onClick: () => { closeModal(); onYes(); } },
  ]);
}

/* ---------- Badges ---------- */
function statusBadge(status) {
  const s = (status || '').toUpperCase();
  if (s === 'FINALIZADA') return '<span class="badge finalizada">Finalizada</span>';
  if (s === 'AGUARDANDO_APROVACAO') return '<span class="badge pendente">Aguardando aprovação</span>';
  if (s === 'APROVADA') return '<span class="badge aprovada">Aprovada</span>';
  if (s === 'REPROVADA') return '<span class="badge reprovada">Reprovada</span>';
  return '<span class="badge aberta">Aberta</span>';
}
function aprovBadge(st) {
  const s = (st || 'NAO_ENVIADO').toUpperCase();
  if (s === 'PENDENTE') return '<span class="badge pendente">Aguardando cliente</span>';
  if (s === 'APROVADA') return '<span class="badge aprovada">Aprovado pelo cliente</span>';
  if (s === 'REPROVADA') return '<span class="badge reprovada">Recusado pelo cliente</span>';
  return '<span class="badge nao-pago">Não enviado</span>';
}

/* ---------- Router ---------- */
const routes = {
  dashboard: renderDashboard,
  clientes: renderClientes,
  veiculos: renderVeiculos,
  ordens: renderOrdens,
  catalogo: renderCatalogo,
  vistorias: renderVistorias,
};
let currentView = 'dashboard';

document.querySelectorAll('.nav button').forEach((b) => {
  b.onclick = () => setView(b.dataset.view);
});
function setView(name) {
  currentView = name;
  document.querySelectorAll('.nav button').forEach((b) =>
    b.classList.toggle('active', b.dataset.view === name)
  );
  (routes[name] || renderDashboard)();
}

function loading() { view.innerHTML = '<div class="loading"><span class="spinner"></span> Carregando...</div>'; }
function topbar(title, actionsHtml = '') {
  return `<div class="topbar"><h2>${title}</h2><div class="actions">${actionsHtml}</div></div>`;
}

/* ============================================================
   PAINEL / DASHBOARD
   ============================================================ */
let charts = {};
function destruirCharts() {
  Object.values(charts).forEach((c) => { try { c.destroy(); } catch (e) { /* já destruído */ } });
  charts = {};
}

async function renderDashboard() {
  loading();
  destruirCharts();
  try {
    const d = await API.get('/gestao/dashboard');
    view.innerHTML =
      topbar('Gestão', '<button class="btn" id="btn-exportar-relatorio">🖨️ Exportar relatório (PDF)</button>') +
      `<div class="grid kpi">
        <div class="card kpi-card blue"><div class="label">OS abertas</div><div class="value">${d.osAbertas.qtd}</div><div class="sub">${UI.money(d.osAbertas.valor)}</div></div>
        <div class="card kpi-card ok"><div class="label">OS finalizadas</div><div class="value">${d.osFechadas.qtd}</div><div class="sub">${UI.money(d.osFechadas.valor)}</div></div>
        <div class="card kpi-card warn"><div class="label">A receber</div><div class="value">${UI.money(d.aReceber)}</div><div class="sub">OS finalizadas não pagas</div></div>
        <div class="card kpi-card ok"><div class="label">Recebido</div><div class="value">${UI.money(d.recebido)}</div><div class="sub">OS finalizadas pagas</div></div>
        <div class="card kpi-card accent"><div class="label">Aguardando aprovação</div><div class="value">${d.aguardandoAprovacao}</div><div class="sub">cliente ainda não respondeu</div></div>
        <div class="card kpi-card blue"><div class="label">Peças</div><div class="value">${UI.money(d.pecasTotal)}</div></div>
        <div class="card kpi-card blue"><div class="label">Serviços</div><div class="value">${UI.money(d.servicosTotal)}</div></div>
        <div class="card kpi-card"><div class="label">Clientes</div><div class="value">${d.totalClientes}</div></div>
        <div class="card kpi-card"><div class="label">Veículos</div><div class="value">${d.totalVeiculos}</div></div>
        <div class="card kpi-card"><div class="label">Vistorias</div><div class="value">${d.totalVistorias}</div></div>
      </div>

      <div class="grid charts" style="margin-top:18px">
        <div class="card"><h3 class="chart-title">Peças x Serviços</h3><div class="chart-box"><canvas id="chartPecasServicos"></canvas></div></div>
        <div class="card"><h3 class="chart-title">OS: abertas x finalizadas</h3><div class="chart-box"><canvas id="chartOs"></canvas></div></div>
        <div class="card"><h3 class="chart-title">Financeiro</h3><div class="chart-box"><canvas id="chartFinanceiro"></canvas></div></div>
      </div>`;

    document.getElementById('btn-exportar-relatorio').onclick = () => exportarRelatorio(d);

    const CORES = ['#2563eb', '#f59e0b', '#16a34a', '#dc2626', '#7c3aed', '#0891b2'];

    charts.ps = new Chart(document.getElementById('chartPecasServicos'), {
      type: 'doughnut',
      data: {
        labels: ['Peças', 'Serviços'],
        datasets: [{ data: [d.pecasTotal, d.servicosTotal], backgroundColor: [CORES[0], CORES[1]] }],
      },
      options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } },
    });

    charts.os = new Chart(document.getElementById('chartOs'), {
      type: 'bar',
      data: {
        labels: ['Abertas', 'Finalizadas'],
        datasets: [{ label: 'Quantidade', data: [d.osAbertas.qtd, d.osFechadas.qtd], backgroundColor: [CORES[0], CORES[2]] }],
      },
      options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } },
    });

    charts.fin = new Chart(document.getElementById('chartFinanceiro'), {
      type: 'bar',
      data: {
        labels: ['A receber', 'Recebido', 'Em aberto'],
        datasets: [{ label: 'R$', data: [d.aReceber, d.recebido, d.osAbertas.valor], backgroundColor: [CORES[1], CORES[2], CORES[0]] }],
      },
      options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } },
    });
  } catch (e) {
    view.innerHTML = topbar('Gestão') + `<div class="empty">Erro ao carregar: ${UI.esc(e.message)}</div>`;
  }
}

async function exportarRelatorio(d) {
  try {
    const ordens = await API.get('/ordens');
    const empresa = 'Sistema Mec — Oficina Mecânica';
    const dataStr = new Date().toLocaleString('pt-BR');
    const linhas = ordens.map((o) => `
      <tr>
        <td>#${o.id}</td>
        <td>${UI.esc(o.cliente_nome)}</td>
        <td>${UI.esc(o.marca)} ${UI.esc(o.modelo)} (${UI.esc(o.placa || '—')})</td>
        <td>${UI.esc(o.status)}</td>
        <td class="right">${UI.money(o.valor_total)}</td>
      </tr>`).join('');

    const html = `<!DOCTYPE html><html lang="pt-BR"><head><meta charset="UTF-8">
      <title>Relatório Gerencial</title>
      <style>
        body { font-family: Arial, sans-serif; color:#111; padding:28px; }
        h1 { font-size:22px; margin:0 0 2px; }
        .sub { color:#666; margin-bottom:18px; }
        .kpis { display:grid; grid-template-columns:repeat(3,1fr); gap:12px; margin-bottom:20px; }
        .kpi { border:1px solid #ddd; border-radius:8px; padding:12px; }
        .kpi .l { color:#666; font-size:12px; text-transform:uppercase; }
        .kpi .v { font-size:20px; font-weight:bold; margin-top:4px; }
        table { width:100%; border-collapse:collapse; margin-top:6px; }
        th, td { border-bottom:1px solid #e5e5e5; padding:8px; text-align:left; font-size:13px; }
        th { background:#f3f4f6; }
        .right { text-align:right; }
        .total { font-size:18px; font-weight:bold; margin-top:14px; text-align:right; }
        @media print { .noprint { display:none; } }
      </style></head><body>
      <h1>${empresa}</h1>
      <div class="sub">Relatório gerencial — gerado em ${dataStr}</div>
      <div class="kpis">
        <div class="kpi"><div class="l">OS abertas</div><div class="v">${d.osAbertas.qtd} · ${UI.money(d.osAbertas.valor)}</div></div>
        <div class="kpi"><div class="l">OS finalizadas</div><div class="v">${d.osFechadas.qtd} · ${UI.money(d.osFechadas.valor)}</div></div>
        <div class="kpi"><div class="l">A receber</div><div class="v">${UI.money(d.aReceber)}</div></div>
        <div class="kpi"><div class="l">Recebido</div><div class="v">${UI.money(d.recebido)}</div></div>
        <div class="kpi"><div class="l">Peças</div><div class="v">${UI.money(d.pecasTotal)}</div></div>
        <div class="kpi"><div class="l">Serviços</div><div class="v">${UI.money(d.servicosTotal)}</div></div>
      </div>
      <h3>Ordens de Serviço</h3>
      <table><thead><tr><th>OS</th><th>Cliente</th><th>Veículo</th><th>Status</th><th class="right">Total</th></tr></thead>
      <tbody>${linhas || '<tr><td colspan="5">Nenhuma OS.</td></tr>'}</tbody></table>
      <div class="total">Total geral: ${UI.money(ordens.reduce((s, o) => s + Number(o.valor_total || 0), 0))}</div>
      <div class="noprint" style="margin-top:24px;text-align:center">
        <button onclick="window.print()" style="padding:10px 18px;font-size:15px;cursor:pointer">Imprimir / Salvar PDF</button>
      </div>
      <script>window.onload = function(){ setTimeout(function(){ window.print(); }, 400); };<\/script>
      </body></html>`;

    const win = window.open('', '_blank');
    if (!win) { UI.toast('Permita pop-ups para exportar o relatório', 'error'); return; }
    win.document.open();
    win.document.write(html);
    win.document.close();
  } catch (e) {
    UI.toast(e.message, 'error');
  }
}

/* ============================================================
   CLIENTES
   ============================================================ */
async function renderClientes() {
  loading();
  try {
    const clientes = await API.get('/clientes');
    let html = topbar('Clientes', '<button class="btn" id="btn-novo-cliente">+ Novo cliente</button>');
    if (clientes.length === 0) {
      html += '<div class="empty">Nenhum cliente cadastrado ainda.</div>';
    } else {
      html += '<div class="list">';
      clientes.forEach((c) => {
        html += `<div class="row-item">
          <div class="info">
            <div class="title">${UI.esc(c.nome)}</div>
            <div class="subtitle">${UI.esc(c.telefone || 'sem telefone')} · ${UI.esc(c.email || 'sem e-mail')}</div>
          </div>
          <div class="row-actions">
            <button class="btn secondary sm" data-edit="${c.id}">Editar</button>
            <button class="btn danger sm" data-del="${c.id}">Excluir</button>
          </div>
        </div>`;
      });
      html += '</div>';
    }
    view.innerHTML = html;
    document.getElementById('btn-novo-cliente').onclick = () => clienteForm();
    view.querySelectorAll('[data-edit]').forEach((b) => {
      b.onclick = () => clienteForm(clientes.find((c) => c.id == b.dataset.edit));
    });
    view.querySelectorAll('[data-del]').forEach((b) => {
      b.onclick = () => confirmar('Excluir este cliente? Isso remove veículos e OS vinculados.', async () => {
        await API.del(`/clientes/${b.dataset.del}`);
        UI.toast('Cliente excluído', 'ok');
        renderClientes();
      });
    });
  } catch (e) {
    view.innerHTML = topbar('Clientes') + `<div class="empty">Erro: ${UI.esc(e.message)}</div>`;
  }
}

function clienteForm(c) {
  const isEdit = !!c;
  openModal(isEdit ? 'Editar cliente' : 'Novo cliente', `
    <label>Nome *</label>
    <input id="f-nome" value="${UI.esc(c?.nome || '')}" />
    <div class="form-row">
      <div><label>Telefone</label><input id="f-tel" value="${UI.esc(c?.telefone || '')}" placeholder="(00) 00000-0000" /></div>
      <div><label>E-mail</label><input id="f-email" value="${UI.esc(c?.email || '')}" /></div>
    </div>
    <label>Observação</label>
    <textarea id="f-obs">${UI.esc(c?.observacao || '')}</textarea>
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Salvar', onClick: async () => {
      const body = {
        nome: document.getElementById('f-nome').value.trim(),
        telefone: document.getElementById('f-tel').value.trim(),
        email: document.getElementById('f-email').value.trim(),
        observacao: document.getElementById('f-obs').value.trim(),
      };
      if (!body.nome) { UI.toast('Informe o nome', 'error'); return; }
      if (body.email && !UI.isEmail(body.email)) { UI.toast('E-mail inválido', 'error'); return; }
      try {
        if (isEdit) await API.put(`/clientes/${c.id}`, body);
        else await API.post('/clientes', body);
        closeModal(); UI.toast('Cliente salvo', 'ok'); renderClientes();
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);
}

/* ============================================================
   VEÍCULOS
   ============================================================ */
async function renderVeiculos() {
  loading();
  try {
    const veiculos = await API.get('/veiculos');
    let html = topbar('Veículos', '<button class="btn" id="btn-novo-veiculo">+ Novo veículo</button>');
    if (veiculos.length === 0) {
      html += '<div class="empty">Nenhum veículo cadastrado.</div>';
    } else {
      html += '<div class="list">';
      veiculos.forEach((v) => {
        html += `<div class="row-item">
          <div class="info">
            <div class="title">${UI.esc(v.marca)} ${UI.esc(v.modelo)} · ${UI.esc(v.placa || 's/ placa')}</div>
            <div class="subtitle">${UI.esc(v.cliente_nome)} · ${UI.esc(v.ano || '—')} · ${UI.esc(v.cor || '—')}</div>
          </div>
          <div class="row-actions">
            <button class="btn secondary sm" data-edit="${v.id}">Editar</button>
            <button class="btn danger sm" data-del="${v.id}">Excluir</button>
          </div>
        </div>`;
      });
      html += '</div>';
    }
    view.innerHTML = html;
    document.getElementById('btn-novo-veiculo').onclick = () => veiculoForm();
    view.querySelectorAll('[data-edit]').forEach((b) => {
      b.onclick = () => veiculoForm(veiculos.find((v) => v.id == b.dataset.edit));
    });
    view.querySelectorAll('[data-del]').forEach((b) => {
      b.onclick = () => confirmar('Excluir este veículo? Remove OS vinculadas.', async () => {
        await API.del(`/veiculos/${b.dataset.del}`);
        UI.toast('Veículo excluído', 'ok'); renderVeiculos();
      });
    });
  } catch (e) {
    view.innerHTML = topbar('Veículos') + `<div class="empty">Erro: ${UI.esc(e.message)}</div>`;
  }
}

async function veiculoForm(v) {
  const isEdit = !!v;
  const clientes = await API.get('/clientes');
  if (clientes.length === 0) { UI.toast('Cadastre um cliente antes', 'error'); return; }
  const options = clientes.map((c) =>
    `<option value="${c.id}" ${v && v.cliente_id == c.id ? 'selected' : ''}>${UI.esc(c.nome)}</option>`
  ).join('');
  openModal(isEdit ? 'Editar veículo' : 'Novo veículo', `
    <label>Cliente *</label>
    <select id="f-cli">${options}</select>
    <div class="form-row">
      <div><label>Marca</label><input id="f-marca" value="${UI.esc(v?.marca || '')}" /></div>
      <div><label>Modelo</label><input id="f-modelo" value="${UI.esc(v?.modelo || '')}" /></div>
    </div>
    <div class="form-row">
      <div>
        <label>Placa</label>
        <input id="f-placa" value="${UI.esc(v?.placa || '')}" style="text-transform:uppercase" placeholder="ABC1234 ou ABC1D23" autocomplete="off" />
        <small id="placa-status" class="hint"></small>
      </div>
      <div><label>Ano</label><input id="f-ano" value="${UI.esc(v?.ano || '')}" /></div>
    </div>
    <label>Cor</label>
    <input id="f-cor" value="${UI.esc(v?.cor || '')}" />
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Salvar', onClick: async () => {
      const body = {
        cliente_id: Number(document.getElementById('f-cli').value),
        marca: document.getElementById('f-marca').value.trim(),
        modelo: document.getElementById('f-modelo').value.trim(),
        placa: document.getElementById('f-placa').value.trim().toUpperCase(),
        ano: document.getElementById('f-ano').value.trim(),
        cor: document.getElementById('f-cor').value.trim(),
      };
      try {
        if (isEdit) await API.put(`/veiculos/${v.id}`, body);
        else await API.post('/veiculos', body);
        closeModal(); UI.toast('Veículo salvo', 'ok'); renderVeiculos();
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);

  wirePlacaLookup();
}

// Consulta automática de placa ao sair do campo (sem botão), igual ao app Android.
function wirePlacaLookup() {
  const inpPlaca = document.getElementById('f-placa');
  const status = document.getElementById('placa-status');
  if (!inpPlaca) return;
  let ultimaConsulta = '';

  inpPlaca.addEventListener('blur', async () => {
    const placa = inpPlaca.value.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
    inpPlaca.value = placa;
    if (!placa || placa === ultimaConsulta) return;
    const formatoOk = /^[A-Z]{3}[0-9][A-Z][0-9]{2}$/.test(placa) || /^[A-Z]{3}[0-9]{4}$/.test(placa);
    if (!formatoOk) {
      if (status) { status.textContent = 'Placa incompleta — preencha os dados manualmente.'; status.className = 'hint warn'; }
      return;
    }
    ultimaConsulta = placa;
    if (status) { status.textContent = 'Consultando placa…'; status.className = 'hint loading'; }
    try {
      const d = await API.get(`/placa/${encodeURIComponent(placa)}`);
      const setIf = (id, val) => { if (val) document.getElementById(id).value = val; };
      setIf('f-marca', d.marca);
      setIf('f-modelo', d.modelo);
      setIf('f-ano', d.ano);
      setIf('f-cor', d.cor);
      if (status) {
        status.textContent = `✓ ${[d.marca, d.modelo, d.ano].filter(Boolean).join(' ')}`.trim();
        status.className = 'hint ok';
      }
    } catch (e) {
      ultimaConsulta = '';
      if (status) { status.textContent = e.message || 'Não foi possível consultar a placa.'; status.className = 'hint warn'; }
    }
  });
}

/* ============================================================
   ORDENS DE SERVIÇO
   ============================================================ */
async function renderOrdens() {
  loading();
  try {
    const ordens = await API.get('/ordens');
    let html = topbar('Ordens de Serviço', '<button class="btn" id="btn-nova-os">+ Nova OS</button>');
    if (ordens.length === 0) {
      html += '<div class="empty">Nenhuma OS cadastrada.</div>';
    } else {
      html += '<div class="list">';
      ordens.forEach((o) => {
        html += `<div class="row-item">
          <div class="info">
            <div class="title">OS #${o.id} · ${UI.esc(o.marca)} ${UI.esc(o.modelo)} (${UI.esc(o.placa || '—')})</div>
            <div class="subtitle">${UI.esc(o.cliente_nome)} · ${UI.esc(o.data)} · ${UI.money(o.valor_total)}</div>
          </div>
          <div class="row-actions">
            ${statusBadge(o.status)}
            <button class="btn secondary sm" data-open="${o.id}">Abrir</button>
          </div>
        </div>`;
      });
      html += '</div>';
    }
    view.innerHTML = html;
    document.getElementById('btn-nova-os').onclick = () => osForm();
    view.querySelectorAll('[data-open]').forEach((b) => {
      b.onclick = () => renderOsDetail(b.dataset.open);
    });
  } catch (e) {
    view.innerHTML = topbar('Ordens de Serviço') + `<div class="empty">Erro: ${UI.esc(e.message)}</div>`;
  }
}

async function osForm() {
  const veiculos = await API.get('/veiculos');
  if (veiculos.length === 0) { UI.toast('Cadastre um veículo antes', 'error'); return; }
  const options = veiculos.map((v) =>
    `<option value="${v.id}" data-cli="${v.cliente_id}">${UI.esc(v.marca)} ${UI.esc(v.modelo)} - ${UI.esc(v.placa || 's/placa')} (${UI.esc(v.cliente_nome)})</option>`
  ).join('');
  openModal('Nova Ordem de Serviço', `
    <label>Veículo *</label>
    <select id="f-veic">${options}</select>
    <label>Descrição / relato do problema</label>
    <textarea id="f-desc" placeholder="Ex.: Barulho na suspensão dianteira"></textarea>
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Criar OS', onClick: async () => {
      const sel = document.getElementById('f-veic');
      const opt = sel.options[sel.selectedIndex];
      const body = {
        veiculo_id: Number(sel.value),
        cliente_id: Number(opt.dataset.cli),
        descricao: document.getElementById('f-desc').value.trim(),
      };
      try {
        const os = await API.post('/ordens', body);
        closeModal(); UI.toast('OS criada', 'ok'); renderOsDetail(os.id);
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);
}

async function renderOsDetail(id) {
  loading();
  try {
    const o = await API.get(`/ordens/${id}`);
    const finalizada = (o.status || '').toUpperCase() === 'FINALIZADA';
    const removidoBadge = ' <span class="badge reprovada">removido pelo cliente</span>';
    const servRows = o.servicos.length
      ? o.servicos.map((s) => `<tr class="${s.aprovado == 0 ? 'item-removido' : ''}"><td>${UI.esc(s.descricao)}${s.aprovado == 0 ? removidoBadge : ''}</td><td class="right">${UI.money(s.valor)}</td>
          <td class="right"><button class="btn danger sm" data-delserv="${s.id}">×</button></td></tr>`).join('')
      : '<tr><td colspan="3" style="color:var(--muted)">Nenhum serviço.</td></tr>';
    const pecaRows = o.pecas.length
      ? o.pecas.map((p) => `<tr class="${p.aprovado == 0 ? 'item-removido' : ''}"><td>${UI.esc(p.descricao)}${p.aprovado == 0 ? removidoBadge : ''}</td><td class="right">${Number(p.quantidade)}</td>
          <td class="right">${UI.money(p.valor)}</td><td class="right">${UI.money(p.quantidade * p.valor)}</td>
          <td class="right"><button class="btn danger sm" data-delpeca="${p.id}">×</button></td></tr>`).join('')
      : '<tr><td colspan="5" style="color:var(--muted)">Nenhuma peça.</td></tr>';

    const vistoriaRows = o.vistorias.length
      ? o.vistorias.map((v) => {
          const tipoBadge = v.tipo === 'SAIDA' ? '<span class="badge saida">Saída</span>' : '<span class="badge entrada">Entrada</span>';
          const stBadge = v.status === 'CONCLUIDA'
            ? '<span class="badge aprovada">Concluído</span>'
            : (v.token ? '<span class="badge nao-pago">Aguardando mecânico</span>' : '');
          const linkBtn = (v.token && v.status !== 'CONCLUIDA') ? `<button class="btn secondary sm" data-cklink="1" data-tipo="${v.tipo}">🔗 Link</button>` : '';
          return `<div class="row-item" style="margin-bottom:8px">
            <div class="info"><div class="title">${tipoBadge} ${stBadge} ${UI.esc(v.data)}</div>
            <div class="subtitle">KM: ${UI.esc(v.quilometragem || '—')} · Combustível: ${UI.esc(v.nivel_combustivel || '—')}</div></div>
            <div class="row-actions">${linkBtn}<button class="btn secondary sm" data-openvist="${v.id}">Ver</button></div>
            </div>`;
        }).join('')
      : '<div style="color:var(--muted)">Nenhuma vistoria registrada.</div>';

    view.innerHTML =
      topbar(`OS #${o.id}`, '<button class="btn secondary" id="btn-voltar">← Voltar</button>') +
      `<div class="card">
        <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px">
          <div>
            <div class="title" style="font-size:18px;font-weight:800">${UI.esc(o.marca)} ${UI.esc(o.modelo)} · ${UI.esc(o.placa || '—')}</div>
            <div class="subtitle" style="color:var(--muted)">${UI.esc(o.cliente_nome)} · ${UI.esc(o.cliente_telefone || '')}</div>
            <div style="margin-top:8px">${statusBadge(o.status)} ${aprovBadge(o.aprovacao_status)} ${o.pago ? '<span class="badge pago">Pago</span>' : '<span class="badge nao-pago">Não pago</span>'}</div>
          </div>
        </div>
        ${o.descricao ? `<p style="margin-top:12px;color:#334155"><b>Relato:</b> ${UI.esc(o.descricao)}</p>` : ''}
      </div>`+

      `<div class="section-title">Serviços (mão de obra)
        <button class="btn sm" id="btn-add-serv" ${finalizada ? 'disabled' : ''}>+ Serviço</button></div>
      <table class="mini-table"><thead><tr><th>Descrição</th><th class="right">Valor</th><th></th></tr></thead><tbody>${servRows}</tbody></table>`+

      `<div class="section-title">Peças / produtos
        <button class="btn sm" id="btn-add-peca" ${finalizada ? 'disabled' : ''}>+ Peça</button></div>
      <table class="mini-table"><thead><tr><th>Descrição</th><th class="right">Qtd</th><th class="right">Unit.</th><th class="right">Subtotal</th><th></th></tr></thead><tbody>${pecaRows}</tbody></table>`+

      `<div class="total-line"><span>Total</span><span>${UI.money(o.valor_total)}</span></div>`+

      `<div class="section-title">Vistorias / Checklist
        <span>
          <button class="btn sm" id="btn-ck-link">🔗 Link p/ mecânico</button>
          <button class="btn sm secondary" id="btn-vist-entrada">+ Entrada</button>
          <button class="btn sm secondary warn" id="btn-vist-saida">+ Saída</button>
        </span></div>
      ${vistoriaRows}`+

      `<div class="section-title">Aprovação do cliente</div>
      <div class="card">
        <p style="margin:0 0 10px;color:#334155">Envie o orçamento para o cliente aprovar antes de executar o serviço.</p>
        <div class="row-actions" style="flex-wrap:wrap">
          <button class="btn" id="btn-enviar-aprov">📤 Gerar link de aprovação</button>
          <button class="btn ${o.pago ? 'secondary' : 'ok'}" id="btn-pago">${o.pago ? 'Marcar como não pago' : '💰 Marcar como pago'}</button>
          <button class="btn ${finalizada ? 'secondary' : 'ok'}" id="btn-finalizar">${finalizada ? 'Reabrir OS' : '✔ Finalizar OS'}</button>
          <button class="btn danger" id="btn-del-os">Excluir OS</button>
        </div>
      </div>`;

    document.getElementById('btn-voltar').onclick = () => renderOrdens();

    document.getElementById('btn-add-serv').onclick = () => addServicoForm(o.id);
    document.getElementById('btn-add-peca').onclick = () => addPecaForm(o.id);
    view.querySelectorAll('[data-delserv]').forEach((b) => {
      b.onclick = async () => { await API.del(`/ordens/${o.id}/servicos/${b.dataset.delserv}`); renderOsDetail(o.id); };
    });
    view.querySelectorAll('[data-delpeca]').forEach((b) => {
      b.onclick = async () => { await API.del(`/ordens/${o.id}/pecas/${b.dataset.delpeca}`); renderOsDetail(o.id); };
    });

    document.getElementById('btn-vist-entrada').onclick = () => vistoriaForm(o, 'ENTRADA');
    document.getElementById('btn-vist-saida').onclick = () => vistoriaForm(o, 'SAIDA');
    document.getElementById('btn-ck-link').onclick = () => escolherTipoChecklist(o);
    view.querySelectorAll('[data-cklink]').forEach((b) => {
      b.onclick = () => gerarChecklistLink(o, b.dataset.tipo);
    });
    view.querySelectorAll('[data-openvist]').forEach((b) => {
      b.onclick = () => verVistoria(b.dataset.openvist, o.id);
    });

    document.getElementById('btn-enviar-aprov').onclick = () => enviarAprovacao(o.id);
    document.getElementById('btn-pago').onclick = async () => {
      await API.put(`/ordens/${o.id}`, { pago: o.pago ? 0 : 1 });
      renderOsDetail(o.id);
    };
    document.getElementById('btn-finalizar').onclick = async () => {
      await API.put(`/ordens/${o.id}`, { status: finalizada ? 'ABERTA' : 'FINALIZADA' });
      UI.toast(finalizada ? 'OS reaberta' : 'OS finalizada', 'ok');
      renderOsDetail(o.id);
    };
    document.getElementById('btn-del-os').onclick = () =>
      confirmar('Excluir esta OS?', async () => { await API.del(`/ordens/${o.id}`); UI.toast('OS excluída', 'ok'); renderOrdens(); });
  } catch (e) {
    view.innerHTML = topbar('OS') + `<div class="empty">Erro: ${UI.esc(e.message)}</div>`;
  }
}

/* ============================================================
   Catálogo — produtos (peças) e serviços cadastrados
   ============================================================ */
async function renderCatalogo() {
  loading();
  const [produtos, servicos] = await Promise.all([
    API.get('/catalogo/produtos'),
    API.get('/catalogo/servicos'),
  ]);

  const prodRows = produtos.length
    ? produtos.map((p) => `<tr>
        <td>${UI.esc(p.nome)}</td>
        <td class="right">${UI.money(p.valor)}</td>
        <td>${UI.esc(p.unidade || 'un')}</td>
        <td class="right">
          <button class="btn secondary sm" data-eprod="${p.id}">Editar</button>
          <button class="btn danger sm" data-dprod="${p.id}">×</button>
        </td></tr>`).join('')
    : '<tr><td colspan="4" style="color:var(--muted)">Nenhum produto cadastrado.</td></tr>';

  const servRows = servicos.length
    ? servicos.map((s) => `<tr>
        <td>${UI.esc(s.nome)}</td>
        <td class="right">${UI.money(s.valor)}</td>
        <td class="right">
          <button class="btn secondary sm" data-eserv="${s.id}">Editar</button>
          <button class="btn danger sm" data-dserv="${s.id}">×</button>
        </td></tr>`).join('')
    : '<tr><td colspan="3" style="color:var(--muted)">Nenhum serviço cadastrado.</td></tr>';

  view.innerHTML = topbar('Catálogo') + `
    <div class="grid-2">
      <div class="card">
        <div class="topbar" style="margin:0 0 8px">
          <h3 style="margin:0">🔩 Produtos / Peças</h3>
          <div class="actions"><button class="btn sm" id="btn-novo-prod">+ Produto</button></div>
        </div>
        <table class="mini-table">
          <thead><tr><th>Nome</th><th class="right">Valor</th><th>Un.</th><th></th></tr></thead>
          <tbody>${prodRows}</tbody>
        </table>
      </div>
      <div class="card">
        <div class="topbar" style="margin:0 0 8px">
          <h3 style="margin:0">🛠️ Serviços</h3>
          <div class="actions"><button class="btn sm" id="btn-novo-serv">+ Serviço</button></div>
        </div>
        <table class="mini-table">
          <thead><tr><th>Nome</th><th class="right">Valor</th><th></th></tr></thead>
          <tbody>${servRows}</tbody>
        </table>
      </div>
    </div>
  `;

  document.getElementById('btn-novo-prod').onclick = () => produtoForm();
  document.getElementById('btn-novo-serv').onclick = () => servicoCatalogoForm();
  view.querySelectorAll('[data-eprod]').forEach((b) => {
    b.onclick = () => produtoForm(produtos.find((p) => p.id == b.dataset.eprod));
  });
  view.querySelectorAll('[data-dprod]').forEach((b) => {
    b.onclick = () => confirmar('Excluir este produto do catálogo?', async () => {
      await API.del(`/catalogo/produtos/${b.dataset.dprod}`); renderCatalogo();
    });
  });
  view.querySelectorAll('[data-eserv]').forEach((b) => {
    b.onclick = () => servicoCatalogoForm(servicos.find((s) => s.id == b.dataset.eserv));
  });
  view.querySelectorAll('[data-dserv]').forEach((b) => {
    b.onclick = () => confirmar('Excluir este serviço do catálogo?', async () => {
      await API.del(`/catalogo/servicos/${b.dataset.dserv}`); renderCatalogo();
    });
  });
}

function produtoForm(p) {
  const isEdit = !!p;
  openModal(isEdit ? 'Editar produto' : 'Novo produto', `
    <label>Nome *</label>
    <input id="pr-nome" value="${UI.esc(p?.nome || '')}" placeholder="Ex.: Filtro de óleo" />
    <div class="form-row">
      <div><label>Valor (R$)</label><input id="pr-val" type="number" step="0.01" value="${p?.valor ?? 0}" /></div>
      <div><label>Unidade</label><input id="pr-un" value="${UI.esc(p?.unidade || 'un')}" placeholder="un, L, kg..." /></div>
    </div>
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Salvar', onClick: async () => {
      const body = {
        nome: document.getElementById('pr-nome').value.trim(),
        valor: Number(document.getElementById('pr-val').value) || 0,
        unidade: document.getElementById('pr-un').value.trim() || 'un',
      };
      if (!body.nome) { UI.toast('Informe o nome', 'error'); return; }
      try {
        if (isEdit) await API.put(`/catalogo/produtos/${p.id}`, body);
        else await API.post('/catalogo/produtos', body);
        closeModal(); UI.toast('Produto salvo', 'ok'); renderCatalogo();
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);
}

function servicoCatalogoForm(s) {
  const isEdit = !!s;
  openModal(isEdit ? 'Editar serviço' : 'Novo serviço', `
    <label>Nome *</label>
    <input id="sc-nome" value="${UI.esc(s?.nome || '')}" placeholder="Ex.: Troca de óleo" />
    <label>Valor (R$)</label>
    <input id="sc-val" type="number" step="0.01" value="${s?.valor ?? 0}" />
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Salvar', onClick: async () => {
      const body = {
        nome: document.getElementById('sc-nome').value.trim(),
        valor: Number(document.getElementById('sc-val').value) || 0,
      };
      if (!body.nome) { UI.toast('Informe o nome', 'error'); return; }
      try {
        if (isEdit) await API.put(`/catalogo/servicos/${s.id}`, body);
        else await API.post('/catalogo/servicos', body);
        closeModal(); UI.toast('Serviço salvo', 'ok'); renderCatalogo();
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);
}

async function addServicoForm(osId) {
  let catalogo = [];
  try { catalogo = await API.get('/catalogo/servicos'); } catch { catalogo = []; }
  const opts = ['<option value="">— digitar manualmente —</option>']
    .concat(catalogo.map((s) => `<option value="${s.id}">${UI.esc(s.nome)} — ${UI.money(s.valor)}</option>`))
    .join('');
  openModal('Adicionar serviço', `
    <label>Do catálogo</label>
    <select id="s-cat">${opts}</select>
    <label>Descrição</label><input id="s-desc" placeholder="Ex.: Troca de óleo" />
    <label>Valor (R$)</label><input id="s-val" type="number" step="0.01" value="0" />
    ${catalogo.length ? '' : '<small class="hint">Dica: cadastre serviços no Catálogo para selecionar aqui.</small>'}
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Adicionar', onClick: async () => {
      const body = { descricao: document.getElementById('s-desc').value.trim(), valor: Number(document.getElementById('s-val').value) || 0 };
      if (!body.descricao) { UI.toast('Informe a descrição', 'error'); return; }
      await API.post(`/ordens/${osId}/servicos`, body);
      closeModal(); renderOsDetail(osId);
    } },
  ]);
  document.getElementById('s-cat').onchange = (e) => {
    const item = catalogo.find((s) => s.id == e.target.value);
    if (item) {
      document.getElementById('s-desc').value = item.nome;
      document.getElementById('s-val').value = item.valor;
    }
  };
}

async function addPecaForm(osId) {
  let catalogo = [];
  try { catalogo = await API.get('/catalogo/produtos'); } catch { catalogo = []; }
  const opts = ['<option value="">— digitar manualmente —</option>']
    .concat(catalogo.map((p) => `<option value="${p.id}">${UI.esc(p.nome)} — ${UI.money(p.valor)}</option>`))
    .join('');
  openModal('Adicionar peça', `
    <label>Do catálogo</label>
    <select id="p-cat">${opts}</select>
    <label>Descrição</label><input id="p-desc" placeholder="Ex.: Filtro de óleo" />
    <div class="form-row">
      <div><label>Quantidade</label><input id="p-qtd" type="number" step="1" value="1" /></div>
      <div><label>Valor unitário (R$)</label><input id="p-val" type="number" step="0.01" value="0" /></div>
    </div>
    ${catalogo.length ? '' : '<small class="hint">Dica: cadastre produtos no Catálogo para selecionar aqui.</small>'}
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Adicionar', onClick: async () => {
      const body = {
        descricao: document.getElementById('p-desc').value.trim(),
        quantidade: Number(document.getElementById('p-qtd').value) || 1,
        valor: Number(document.getElementById('p-val').value) || 0,
      };
      if (!body.descricao) { UI.toast('Informe a descrição', 'error'); return; }
      await API.post(`/ordens/${osId}/pecas`, body);
      closeModal(); renderOsDetail(osId);
    } },
  ]);
  document.getElementById('p-cat').onchange = (e) => {
    const item = catalogo.find((p) => p.id == e.target.value);
    if (item) {
      document.getElementById('p-desc').value = item.nome;
      document.getElementById('p-val').value = item.valor;
    }
  };
}

async function enviarAprovacao(osId) {
  try {
    const r = await API.post(`/ordens/${osId}/aprovacao/enviar`, {});
    const encoded = encodeURIComponent(r.mensagem);
    const tel = (r.telefone || '').replace(/\D/g, '');
    const wa = tel ? `https://wa.me/55${tel}?text=${encoded}` : `https://wa.me/?text=${encoded}`;
    openModal('Link de aprovação gerado', `
      <p>Envie este link para o cliente aprovar o orçamento:</p>
      <input id="aprov-link" value="${UI.esc(r.link)}" readonly onclick="this.select()" />
      <div style="margin-top:14px">
        <a class="btn ok block" href="${wa}" target="_blank" rel="noopener">📱 Enviar pelo WhatsApp</a>
      </div>
      <p style="color:var(--muted);font-size:13px;margin-top:12px">A OS ficou marcada como <b>Aguardando aprovação</b>. Quando o cliente responder, o status muda automaticamente.</p>
    `, [
      { label: 'Copiar link', class: 'secondary', onClick: () => {
        const el = document.getElementById('aprov-link'); el.select();
        navigator.clipboard?.writeText(el.value); UI.toast('Link copiado', 'ok');
      } },
      { label: 'Fechar', onClick: () => { closeModal(); renderOsDetail(osId); } },
    ]);
  } catch (e) { UI.toast(e.message, 'error'); }
}

function escolherTipoChecklist(os) {
  openModal('Checklist para o mecânico', `
    <p style="color:#334155;margin-top:0">Gere um link para o mecânico preencher o checklist e anexar fotos pelo celular — sem precisar de login.</p>
    <div class="row-actions" style="flex-direction:column;gap:10px">
      <button class="btn ok block" id="ck-entrada">🚗 Checklist de ENTRADA</button>
      <button class="btn warn block" id="ck-saida">🏁 Checklist de SAÍDA</button>
    </div>
  `, [{ label: 'Cancelar', class: 'secondary', onClick: closeModal }]);
  document.getElementById('ck-entrada').onclick = () => gerarChecklistLink(os, 'ENTRADA');
  document.getElementById('ck-saida').onclick = () => gerarChecklistLink(os, 'SAIDA');
}

async function gerarChecklistLink(os, tipo) {
  try {
    const r = await API.post(`/ordens/${os.id}/checklist/gerar`, { tipo });
    mostrarLinkChecklist(os, r);
  } catch (e) { UI.toast(e.message, 'error'); }
}

function mostrarLinkChecklist(os, r) {
  const tipoTxt = String(r.tipo || '').toUpperCase() === 'SAIDA' ? 'saída' : 'entrada';
  const encoded = encodeURIComponent(r.mensagem || r.link);
  const wa = `https://wa.me/?text=${encoded}`;
  openModal(`Link do checklist de ${tipoTxt}`, `
    <p>Envie este link para o mecânico preencher o checklist e tirar as fotos:</p>
    <input id="ck-link" value="${UI.esc(r.link)}" readonly onclick="this.select()" />
    <div style="margin-top:14px">
      <a class="btn ok block" href="${wa}" target="_blank" rel="noopener">📱 Enviar pelo WhatsApp</a>
    </div>
    <p style="color:var(--muted);font-size:13px;margin-top:12px">Quando o mecânico finalizar, o checklist aparece como <b>Concluído</b> aqui na OS com as fotos.</p>
  `, [
    { label: 'Copiar link', class: 'secondary', onClick: () => {
      const el = document.getElementById('ck-link'); el.select();
      navigator.clipboard?.writeText(el.value); UI.toast('Link copiado', 'ok');
    } },
    { label: 'Fechar', onClick: () => { closeModal(); renderOsDetail(os.id); } },
  ]);
}

/* ============================================================
   VISTORIAS / CHECKLIST
   ============================================================ */
async function renderVistorias() {
  loading();
  try {
    const vistorias = await API.get('/vistorias');
    let html = topbar('Vistorias / Checklist');
    html += '<p style="color:var(--muted);margin-top:-8px">As vistorias são criadas dentro de cada Ordem de Serviço (entrada e saída do veículo).</p>';
    if (vistorias.length === 0) {
      html += '<div class="empty">Nenhuma vistoria registrada. Abra uma OS e registre a vistoria de entrada.</div>';
    } else {
      html += '<div class="list">';
      vistorias.forEach((v) => {
        html += `<div class="row-item">
          <div class="info">
            <div class="title">${v.tipo === 'SAIDA' ? '<span class="badge saida">Saída</span>' : '<span class="badge entrada">Entrada</span>'} ${UI.esc(v.marca)} ${UI.esc(v.modelo)} (${UI.esc(v.placa || '—')})</div>
            <div class="subtitle">OS #${v.os_id} · ${UI.esc(v.data)} · KM ${UI.esc(v.quilometragem || '—')}</div>
          </div>
          <div class="row-actions"><button class="btn secondary sm" data-vist="${v.id}" data-os="${v.os_id}">Ver</button></div>
        </div>`;
      });
      html += '</div>';
    }
    view.innerHTML = html;
    view.querySelectorAll('[data-vist]').forEach((b) => {
      b.onclick = () => verVistoria(b.dataset.vist, b.dataset.os);
    });
  } catch (e) {
    view.innerHTML = topbar('Vistorias') + `<div class="empty">Erro: ${UI.esc(e.message)}</div>`;
  }
}

const NIVEIS = ['VAZIO', '1/4', '1/2', '3/4', 'CHEIO'];

async function vistoriaForm(os, tipo) {
  const itensPadrao = await API.get('/vistorias/itens-padrao');
  const nivelOpts = NIVEIS.map((n) => `<option value="${n}">${n}</option>`).join('');
  const itensHtml = itensPadrao.map((item, i) => `
    <div class="checklist-item" data-i="${i}">
      <div class="item-name">${UI.esc(item)}</div>
      <div class="estado-group" data-estado="OK">
        <button type="button" data-e="OK" class="sel-ok">OK</button>
        <button type="button" data-e="AVARIA">Avaria</button>
        <button type="button" data-e="NAO_APLICA">N/A</button>
      </div>
      <input class="obs" placeholder="Observação" />
    </div>`).join('');

  openModal(`Vistoria de ${tipo === 'SAIDA' ? 'saída' : 'entrada'} — ${os.marca} ${os.modelo}`, `
    <div class="form-row">
      <div><label>Quilometragem</label><input id="v-km" placeholder="Ex.: 84500" /></div>
      <div><label>Nível de combustível</label><select id="v-nivel">${nivelOpts}</select></div>
    </div>
    <label>Responsável pela vistoria</label>
    <input id="v-resp" value="${UI.esc(API.getUser().nome || '')}" />
    <label>Observações gerais</label>
    <textarea id="v-obs" placeholder="Riscos, amassados, itens faltando..."></textarea>
    <div class="section-title" style="margin-bottom:4px">Checklist dos itens</div>
    ${itensHtml}
  `, [
    { label: 'Cancelar', class: 'secondary', onClick: closeModal },
    { label: 'Salvar vistoria', onClick: async () => {
      const itens = [];
      document.querySelectorAll('.checklist-item').forEach((el) => {
        itens.push({
          item: el.querySelector('.item-name').textContent,
          estado: el.querySelector('.estado-group').dataset.estado,
          observacao: el.querySelector('.obs').value.trim(),
        });
      });
      const body = {
        os_id: os.id, veiculo_id: os.veiculo_id, tipo,
        quilometragem: document.getElementById('v-km').value.trim(),
        nivel_combustivel: document.getElementById('v-nivel').value,
        responsavel: document.getElementById('v-resp').value.trim(),
        observacoes: document.getElementById('v-obs').value.trim(),
        itens,
      };
      try {
        await API.post('/vistorias', body);
        closeModal(); UI.toast('Vistoria salva', 'ok'); renderOsDetail(os.id);
      } catch (e) { UI.toast(e.message, 'error'); }
    } },
  ]);

  // Wire estado buttons
  document.querySelectorAll('.checklist-item .estado-group').forEach((grp) => {
    grp.querySelectorAll('button').forEach((btn) => {
      btn.onclick = () => {
        grp.dataset.estado = btn.dataset.e;
        grp.querySelectorAll('button').forEach((b) => { b.className = ''; });
        btn.className = btn.dataset.e === 'OK' ? 'sel-ok' : btn.dataset.e === 'AVARIA' ? 'sel-avaria' : 'sel-na';
      };
    });
  });
}

async function verVistoria(id, osId) {
  try {
    const v = await API.get(`/vistorias/${id}`);
    const rows = v.itens.map((it) => {
      const badge = it.estado === 'AVARIA' ? '<span class="badge reprovada">Avaria</span>'
        : it.estado === 'NAO_APLICA' ? '<span class="badge nao-pago">N/A</span>'
        : '<span class="badge aprovada">OK</span>';
      return `<tr><td>${UI.esc(it.item)}</td><td>${badge}</td><td>${UI.esc(it.observacao || '')}</td></tr>`;
    }).join('');
    const fotosHtml = (v.fotos && v.fotos.length)
      ? `<div class="section-title" style="margin-bottom:6px">Fotos do mecânico (${v.fotos.length})</div>
         <div class="foto-grid">${v.fotos.map((f) => `<a href="${f.url}" target="_blank" rel="noopener"><img src="${f.url}" alt="foto do checklist" loading="lazy" /></a>`).join('')}</div>`
      : '';
    const statusChk = v.status === 'CONCLUIDA'
      ? '<span class="badge aprovada">Concluído</span>'
      : (v.token ? '<span class="badge nao-pago">Aguardando mecânico</span>' : '');
    openModal(`Vistoria de ${v.tipo === 'SAIDA' ? 'saída' : 'entrada'} — ${UI.esc(v.data)}`, `
      <p>${statusChk}</p>
      <p><b>KM:</b> ${UI.esc(v.quilometragem || '—')} &nbsp; <b>Combustível:</b> ${UI.esc(v.nivel_combustivel || '—')}</p>
      <p><b>Responsável:</b> ${UI.esc(v.responsavel || '—')}</p>
      ${v.observacoes ? `<p><b>Obs:</b> ${UI.esc(v.observacoes)}</p>` : ''}
      <table class="mini-table"><thead><tr><th>Item</th><th>Estado</th><th>Observação</th></tr></thead><tbody>${rows}</tbody></table>
      ${fotosHtml}
    `, [
      { label: 'Excluir', class: 'danger', onClick: () => confirmar('Excluir esta vistoria?', async () => {
        await API.del(`/vistorias/${id}`); closeModal(); UI.toast('Vistoria excluída', 'ok'); if (osId) renderOsDetail(osId); else renderVistorias();
      }) },
      { label: 'Fechar', onClick: closeModal },
    ]);
  } catch (e) { UI.toast(e.message, 'error'); }
}

/* ---------- Start ---------- */
setView('dashboard');

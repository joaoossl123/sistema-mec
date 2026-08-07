(function () {
  const content = document.getElementById('content');
  const params = new URLSearchParams(window.location.search);
  const token = params.get('token');
  const BASE = `${window.location.origin}/api/publico/aprovacao`;

  if (!token) {
    content.innerHTML = '<div class="card"><div class="empty">Link inválido. Peça um novo link à oficina.</div></div>';
    return;
  }

  let dados = null;

  async function carregar() {
    try {
      const res = await fetch(`${BASE}/${encodeURIComponent(token)}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Erro');
      dados = data;
      render(data);
    } catch (e) {
      content.innerHTML = `<div class="card"><div class="empty">${UI.esc(e.message)}</div></div>`;
    }
  }

  function jaRespondido(status) {
    return status === 'APROVADA' || status === 'REPROVADA';
  }

  function subtotalPeca(p) { return Number(p.quantidade) * Number(p.valor); }

  // ---------- Já respondido: mostra o que foi mantido / removido ----------
  function renderRespondido(data) {
    const { os, servicos, pecas } = data;
    const aprovado = os.aprovacao_status === 'APROVADA';

    const linha = (desc, valor, mantido) =>
      `<tr class="${mantido ? '' : 'item-removido'}">
        <td>${mantido ? '✅' : '❌'} ${UI.esc(desc)}</td>
        <td class="right">${UI.money(valor)}</td>
      </tr>`;

    const servRows = servicos.map((s) => linha(s.descricao, s.valor, s.aprovado == 1)).join('') || '';
    const pecaRows = pecas.map((p) => linha(`${p.descricao} (${Number(p.quantidade)}x)`, subtotalPeca(p), p.aprovado == 1)).join('') || '';

    content.innerHTML = `
      <div class="result-box card">
        <div class="big-ico">${aprovado ? '✅' : '❌'}</div>
        <h3>${aprovado ? 'Orçamento aprovado!' : 'Orçamento recusado'}</h3>
        <p style="color:var(--muted)">Registrado em ${UI.esc(os.aprovacao_data || '')}. ${aprovado ? 'A oficina já pode iniciar o serviço.' : ''}</p>
      </div>
      ${aprovado ? `
      <div class="card" style="margin-top:14px">
        <div class="section-title" style="margin-top:0">Itens aprovados</div>
        <table class="mini-table">${servRows}${pecaRows}</table>
        <div class="total-line"><span>Total aprovado</span><span>${UI.money(os.valor_total)}</span></div>
      </div>` : ''}
    `;
  }

  // ---------- Pendente: cliente seleciona itens ----------
  function render(data) {
    if (jaRespondido(data.os.aprovacao_status)) { renderRespondido(data); return; }
    const { os, servicos, pecas } = data;

    const servRows = servicos.length
      ? servicos.map((s) => `
        <tr>
          <td><label class="pick"><input type="checkbox" class="chk-serv" data-id="${s.id}" data-valor="${s.valor}" checked> ${UI.esc(s.descricao)}</label></td>
          <td class="right">${UI.money(s.valor)}</td>
        </tr>`).join('')
      : '<tr><td colspan="2" style="color:var(--muted)">Nenhum serviço.</td></tr>';

    const pecaRows = pecas.length
      ? pecas.map((p) => `
        <tr>
          <td><label class="pick"><input type="checkbox" class="chk-peca" data-id="${p.id}" data-valor="${subtotalPeca(p)}" checked> ${UI.esc(p.descricao)} <span style="color:var(--muted)">(${Number(p.quantidade)}x)</span></label></td>
          <td class="right">${UI.money(subtotalPeca(p))}</td>
        </tr>`).join('')
      : '<tr><td colspan="2" style="color:var(--muted)">Nenhuma peça.</td></tr>';

    content.innerHTML = `
      <div class="card">
        <div class="title" style="font-weight:800;font-size:18px">${UI.esc(os.marca)} ${UI.esc(os.modelo)} · ${UI.esc(os.placa || '—')}</div>
        <div style="color:var(--muted)">Cliente: ${UI.esc(os.cliente_nome)} · ${UI.esc(os.data)}</div>
        ${os.descricao ? `<p style="margin-top:10px"><b>Serviço solicitado:</b> ${UI.esc(os.descricao)}</p>` : ''}
      </div>

      <div class="card" style="margin-top:14px">
        <p style="margin:0 0 10px;color:#334155"><b>Selecione o que deseja autorizar.</b> Desmarque o que <u>não</u> quer fazer agora — o total é recalculado automaticamente.</p>

        <div class="section-title" style="margin-top:6px">Serviços</div>
        <table class="mini-table"><tbody>${servRows}</tbody></table>

        <div class="section-title">Peças</div>
        <table class="mini-table"><tbody>${pecaRows}</tbody></table>

        <div class="total-line"><span>Total selecionado</span><span id="total-sel">${UI.money(os.valor_total)}</span></div>
      </div>

      <div class="card" style="margin-top:14px">
        <label>Observação (opcional)</label>
        <textarea id="obs" placeholder="Alguma observação para a oficina?"></textarea>
        <div class="pub-decision">
          <button class="btn danger" id="btn-recusar">❌ Recusar tudo</button>
          <button class="btn ok" id="btn-aprovar">✅ Aprovar selecionados</button>
        </div>
      </div>
    `;

    const recalc = () => {
      let total = 0;
      document.querySelectorAll('.chk-serv:checked, .chk-peca:checked').forEach((c) => {
        total += Number(c.dataset.valor);
      });
      document.getElementById('total-sel').textContent = UI.money(total);
    };
    document.querySelectorAll('.chk-serv, .chk-peca').forEach((c) => (c.onchange = recalc));

    document.getElementById('btn-aprovar').onclick = () => {
      const servicos_aprovados = [...document.querySelectorAll('.chk-serv:checked')].map((c) => Number(c.dataset.id));
      const pecas_aprovados = [...document.querySelectorAll('.chk-peca:checked')].map((c) => Number(c.dataset.id));
      if (servicos_aprovados.length === 0 && pecas_aprovados.length === 0) {
        UI.toast('Selecione ao menos um item, ou clique em Recusar tudo.', 'error');
        return;
      }
      responder('APROVAR', { servicos_aprovados, pecas_aprovados });
    };
    document.getElementById('btn-recusar').onclick = () => responder('RECUSAR', {});
  }

  async function responder(decisao, extra) {
    const obs = document.getElementById('obs')?.value.trim() || '';
    const botoes = document.querySelectorAll('.pub-decision button');
    botoes.forEach((b) => (b.disabled = true));
    try {
      const res = await fetch(`${BASE}/${encodeURIComponent(token)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ decisao, observacao: obs, ...extra }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Erro');
      carregar();
    } catch (e) {
      UI.toast(e.message, 'error');
      botoes.forEach((b) => (b.disabled = false));
    }
  }

  carregar();
})();

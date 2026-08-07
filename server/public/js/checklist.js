(function () {
  const content = document.getElementById('content');
  const params = new URLSearchParams(window.location.search);
  const token = params.get('token');
  const BASE = `${window.location.origin}/api/publico/checklist`;
  const NIVEIS = ['', 'VAZIO', '1/4', '1/2', '3/4', 'CHEIO'];

  let dados = null;

  if (!token) {
    content.innerHTML = '<div class="card"><div class="empty">Link inválido. Peça um novo link à oficina.</div></div>';
    return;
  }

  async function carregar() {
    try {
      const res = await fetch(`${BASE}/${encodeURIComponent(token)}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Erro');
      dados = data;
      render();
    } catch (e) {
      content.innerHTML = `<div class="card"><div class="empty">${UI.esc(e.message)}</div></div>`;
    }
  }

  function estadoBtns(estado) {
    const cls = (e) => (estado === e ? (e === 'OK' ? 'sel-ok' : e === 'AVARIA' ? 'sel-avaria' : 'sel-na') : '');
    return `<div class="estado-group" data-estado="${estado || 'OK'}">
      <button type="button" data-e="OK" class="${cls('OK')}">OK</button>
      <button type="button" data-e="AVARIA" class="${cls('AVARIA')}">Avaria</button>
      <button type="button" data-e="NAO_APLICA" class="${cls('NAO_APLICA')}">N/A</button>
    </div>`;
  }

  function render() {
    const v = dados;
    const tipoTxt = v.tipo === 'SAIDA' ? 'Saída' : 'Entrada';
    const concluido = v.status === 'CONCLUIDA';

    const nivelOpts = NIVEIS.map((n) =>
      `<option value="${n}" ${v.nivel_combustivel === n ? 'selected' : ''}>${n || '—'}</option>`
    ).join('');

    const itensHtml = (v.itens || []).map((it) => `
      <div class="checklist-item" data-item="${UI.esc(it.item)}">
        <div class="item-name">${UI.esc(it.item)}</div>
        ${estadoBtns(it.estado)}
        <input class="obs" placeholder="Observação" value="${UI.esc(it.observacao || '')}" />
      </div>`).join('');

    content.innerHTML = `
      <div class="card">
        <div style="font-weight:800;font-size:18px">${UI.esc(v.marca)} ${UI.esc(v.modelo)} · ${UI.esc(v.placa || '—')}</div>
        <div style="color:var(--muted)">Cliente: ${UI.esc(v.cliente_nome)} · OS #${v.os_id}</div>
        <div style="margin-top:8px">
          <span class="badge ${v.tipo === 'SAIDA' ? 'saida' : 'entrada'}">Checklist de ${tipoTxt}</span>
          ${concluido ? '<span class="badge aprovada">Concluído</span>' : ''}
        </div>
      </div>

      <div class="card" style="margin-top:14px">
        <div class="form-row">
          <div><label>Quilometragem</label><input id="v-km" inputmode="numeric" placeholder="Ex.: 84500" value="${UI.esc(v.quilometragem || '')}" /></div>
          <div><label>Nível de combustível</label><select id="v-nivel">${nivelOpts}</select></div>
        </div>
        <label>Mecânico responsável</label>
        <input id="v-resp" placeholder="Seu nome" value="${UI.esc(v.responsavel || '')}" />
        <label>Observações gerais</label>
        <textarea id="v-obs" placeholder="Riscos, amassados, itens faltando...">${UI.esc(v.observacoes || '')}</textarea>
      </div>

      <div class="card" style="margin-top:14px">
        <div class="section-title" style="margin-top:0">Itens do checklist</div>
        ${itensHtml}
      </div>

      <div class="card" style="margin-top:14px">
        <div class="section-title" style="margin-top:0">Fotos do veículo</div>
        <div id="fotos-grid" class="foto-grid"></div>
        <label class="foto-add" style="margin-top:10px">
          📷 Tirar / anexar foto
          <input id="foto-input" type="file" accept="image/*" capture="environment" multiple />
        </label>
        <small id="foto-status" class="hint"></small>
      </div>

      <div class="card" style="margin-top:14px">
        <button class="btn ok block" id="btn-salvar" style="padding:16px;font-size:16px">✔ Finalizar e enviar checklist</button>
      </div>
    `;

    renderFotos();
    wire();
  }

  function renderFotos() {
    const grid = document.getElementById('fotos-grid');
    if (!grid) return;
    const fotos = dados.fotos || [];
    grid.innerHTML = fotos.length
      ? fotos.map((f) => `
        <div class="foto-thumb">
          <a href="${f.url}" target="_blank" rel="noopener"><img src="${f.url}" alt="foto" loading="lazy" /></a>
          <button class="foto-del" data-fid="${f.id}" title="Remover">×</button>
        </div>`).join('')
      : '<div style="color:var(--muted);font-size:13px">Nenhuma foto ainda. Use o botão abaixo para adicionar.</div>';

    grid.querySelectorAll('.foto-del').forEach((b) => {
      b.onclick = () => removerFoto(b.dataset.fid);
    });
  }

  function wire() {
    document.querySelectorAll('.checklist-item .estado-group').forEach((grp) => {
      grp.querySelectorAll('button').forEach((btn) => {
        btn.onclick = () => {
          grp.dataset.estado = btn.dataset.e;
          grp.querySelectorAll('button').forEach((b) => { b.className = ''; });
          btn.className = btn.dataset.e === 'OK' ? 'sel-ok' : btn.dataset.e === 'AVARIA' ? 'sel-avaria' : 'sel-na';
        };
      });
    });

    document.getElementById('foto-input').onchange = (ev) => enviarFotos(ev.target.files);
    document.getElementById('btn-salvar').onclick = salvar;
  }

  async function enviarFotos(fileList) {
    const files = Array.from(fileList || []);
    if (files.length === 0) return;
    const status = document.getElementById('foto-status');
    let enviadas = 0;
    for (const file of files) {
      status.textContent = `Enviando foto ${enviadas + 1} de ${files.length}...`;
      status.className = 'hint loading';
      try {
        const fd = new FormData();
        fd.append('foto', file);
        const res = await fetch(`${BASE}/${encodeURIComponent(token)}/foto`, { method: 'POST', body: fd });
        const data = await res.json();
        if (!res.ok) throw new Error(data.error || 'Falha no envio');
        dados.fotos = dados.fotos || [];
        dados.fotos.push(data);
        enviadas++;
        renderFotos();
      } catch (e) {
        status.textContent = e.message;
        status.className = 'hint warn';
        return;
      }
    }
    status.textContent = `✓ ${enviadas} foto(s) anexada(s).`;
    status.className = 'hint ok';
    document.getElementById('foto-input').value = '';
  }

  async function removerFoto(fid) {
    try {
      const res = await fetch(`${BASE}/${encodeURIComponent(token)}/foto/${fid}`, { method: 'DELETE' });
      if (!res.ok) {
        const d = await res.json().catch(() => ({}));
        throw new Error(d.error || 'Falha ao remover');
      }
      dados.fotos = (dados.fotos || []).filter((f) => String(f.id) !== String(fid));
      renderFotos();
    } catch (e) {
      UI.toast(e.message, 'error');
    }
  }

  function coletar() {
    const itens = [];
    document.querySelectorAll('.checklist-item').forEach((el) => {
      itens.push({
        item: el.dataset.item,
        estado: el.querySelector('.estado-group').dataset.estado,
        observacao: el.querySelector('.obs').value.trim(),
      });
    });
    return {
      quilometragem: document.getElementById('v-km').value.trim(),
      nivel_combustivel: document.getElementById('v-nivel').value,
      responsavel: document.getElementById('v-resp').value.trim(),
      observacoes: document.getElementById('v-obs').value.trim(),
      itens,
      finalizar: true,
    };
  }

  async function salvar() {
    const btn = document.getElementById('btn-salvar');
    btn.disabled = true;
    btn.textContent = 'Enviando...';
    try {
      const res = await fetch(`${BASE}/${encodeURIComponent(token)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(coletar()),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Erro ao salvar');
      dados = data;
      render();
      window.scrollTo({ top: 0, behavior: 'smooth' });
      UI.toast('Checklist enviado com sucesso!', 'ok');
    } catch (e) {
      UI.toast(e.message, 'error');
      btn.disabled = false;
      btn.textContent = '✔ Finalizar e enviar checklist';
    }
  }

  carregar();
})();

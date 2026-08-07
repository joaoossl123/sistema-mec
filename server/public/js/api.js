/**
 * Cliente de API do Sistema Mec (Web + App Local/Electron).
 * Detecta a base da API automaticamente (mesma origem do servidor).
 */
const API = (() => {
  // Mesma origem em que a página foi servida (funciona no navegador e no Electron).
  const BASE = `${window.location.origin}/api`;
  const TOKEN_KEY = 'sm_token';
  const USER_KEY = 'sm_user';

  function getToken() {
    return localStorage.getItem(TOKEN_KEY);
  }
  function setSession(token, user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user || {}));
  }
  function getUser() {
    try {
      return JSON.parse(localStorage.getItem(USER_KEY) || '{}');
    } catch {
      return {};
    }
  }
  function logout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    window.location.href = 'login.html';
  }

  async function request(method, path, body) {
    const headers = { 'Content-Type': 'application/json' };
    const token = getToken();
    if (token) headers['Authorization'] = `Bearer ${token}`;

    const res = await fetch(`${BASE}${path}`, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
    });

    if (res.status === 401 && !path.startsWith('/auth')) {
      logout();
      throw new Error('Sessão expirada.');
    }

    let data = null;
    const text = await res.text();
    if (text) {
      try { data = JSON.parse(text); } catch { data = text; }
    }
    if (!res.ok) {
      const msg = (data && data.error) || `Erro ${res.status}`;
      throw new Error(msg);
    }
    return data;
  }

  return {
    BASE,
    getToken, setSession, getUser, logout,
    get: (p) => request('GET', p),
    post: (p, b) => request('POST', p, b),
    put: (p, b) => request('PUT', p, b),
    del: (p) => request('DELETE', p),

    // Auth
    login: (email, senha) => request('POST', '/auth/login', { email, senha }),
    register: (nome, email, senha) => request('POST', '/auth/register', { nome, email, senha }),
  };
})();

/* ---------- Helpers de UI compartilhados ---------- */
const UI = {
  money(v) {
    const n = Number(v || 0);
    return n.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
  },
  esc(s) {
    return String(s == null ? '' : s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  },
  isEmail(s) {
    const t = String(s == null ? '' : s).trim();
    return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(t);
  },
  toast(msg, type = '') {
    let t = document.getElementById('toast');
    if (!t) {
      t = document.createElement('div');
      t.id = 'toast';
      t.className = 'toast';
      document.body.appendChild(t);
    }
    t.textContent = msg;
    t.className = `toast show ${type}`;
    clearTimeout(t._to);
    t._to = setTimeout(() => { t.className = 'toast'; }, 2600);
  },
  requireAuth() {
    if (!API.getToken()) {
      window.location.href = 'login.html';
      return false;
    }
    return true;
  },
};

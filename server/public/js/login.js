(function () {
  // Se já está logado, vai direto para o app.
  if (API.getToken()) {
    window.location.href = 'index.html';
    return;
  }

  const tabLogin = document.getElementById('tab-login');
  const tabReg = document.getElementById('tab-register');
  const formLogin = document.getElementById('form-login');
  const formReg = document.getElementById('form-register');
  const msg = document.getElementById('msg');

  function showMsg(text, type) {
    msg.textContent = text;
    msg.className = `msg ${type}`;
  }

  tabLogin.onclick = () => {
    tabLogin.classList.add('active');
    tabReg.classList.remove('active');
    formLogin.style.display = '';
    formReg.style.display = 'none';
    msg.className = 'msg';
  };
  tabReg.onclick = () => {
    tabReg.classList.add('active');
    tabLogin.classList.remove('active');
    formReg.style.display = '';
    formLogin.style.display = 'none';
    msg.className = 'msg';
  };

  formLogin.onsubmit = async (e) => {
    e.preventDefault();
    const btn = formLogin.querySelector('button');
    btn.disabled = true;
    try {
      const email = document.getElementById('login-email').value.trim();
      const senha = document.getElementById('login-senha').value;
      const { token, user } = await API.login(email, senha);
      API.setSession(token, user);
      window.location.href = 'index.html';
    } catch (err) {
      showMsg(err.message, 'error');
      btn.disabled = false;
    }
  };

  // --- Login com Google (opcional): só ativa se o servidor tiver client ID ---
  async function initGoogle() {
    let cfg;
    try {
      cfg = await API.get('/auth/config');
    } catch {
      return; // sem internet/servidor: segue só com e-mail/senha
    }
    if (!cfg || !cfg.googleClientId) return;

    const script = document.createElement('script');
    script.src = 'https://accounts.google.com/gsi/client';
    script.async = true;
    script.defer = true;
    script.onload = () => {
      if (!window.google || !google.accounts) return;
      google.accounts.id.initialize({
        client_id: cfg.googleClientId,
        callback: async (resp) => {
          try {
            const { token, user } = await API.post('/auth/google', { credential: resp.credential });
            API.setSession(token, user);
            window.location.href = 'index.html';
          } catch (err) {
            showMsg(err.message, 'error');
          }
        },
      });
      google.accounts.id.renderButton(document.getElementById('google-btn'), {
        theme: 'outline', size: 'large', text: 'continue_with', locale: 'pt-BR',
      });
      document.getElementById('google-area').style.display = '';
    };
    document.head.appendChild(script);
  }
  initGoogle();

  formReg.onsubmit = async (e) => {
    e.preventDefault();
    const btn = formReg.querySelector('button');
    btn.disabled = true;
    try {
      const nome = document.getElementById('reg-nome').value.trim();
      const email = document.getElementById('reg-email').value.trim();
      const senha = document.getElementById('reg-senha').value;
      if (!UI.isEmail(email)) {
        showMsg('Informe um e-mail válido (ex.: nome@dominio.com).', 'error');
        btn.disabled = false;
        return;
      }
      if (senha.length < 4) {
        showMsg('A senha deve ter ao menos 4 caracteres.', 'error');
        btn.disabled = false;
        return;
      }
      const { token, user } = await API.register(nome, email, senha);
      API.setSession(token, user);
      window.location.href = 'index.html';
    } catch (err) {
      showMsg(err.message, 'error');
      btn.disabled = false;
    }
  };
})();

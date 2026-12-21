(() => {
  const path = location.pathname;
  const active = path === '/admin.html' ? 'manager' : path === '/roleplay.html' ? 'roleplay' : 'home';
  const style = document.createElement('style');
  style.textContent = `
    .dream-shell-header{position:sticky!important;top:0!important;z-index:1000!important;background:#25213f!important;color:#f4d28b!important;border-bottom:1px solid #ffffff20!important;box-shadow:0 5px 24px #0004!important;padding:10px clamp(12px,3vw,34px)!important;min-height:64px!important;display:flex!important;align-items:center!important;justify-content:space-between!important;gap:12px!important;flex-wrap:wrap!important}
    .dream-shell-inner{width:min(100%,1440px);margin:auto;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}
    .dream-shell-brand{font:23px Georgia,serif;letter-spacing:1px;color:#f4d28b;text-decoration:none;white-space:nowrap}
    .dream-shell-nav{display:flex;gap:7px;align-items:center;flex-wrap:wrap}
    .dream-shell-nav a,.dream-shell-action{display:inline-flex;align-items:center;justify-content:center;min-height:42px;padding:8px 12px;border:0;border-radius:9px;background:#40385e;color:#fff9ef;text-decoration:none;font:600 13px Arial;cursor:pointer}
    .dream-shell-nav a.active,.dream-shell-nav a:hover,.dream-shell-action.primary{background:#e8c27b;color:#302342}
    .dream-shell-right{display:flex;align-items:center;gap:7px}
    .dream-shell-user{font-size:12px;color:#c9b8ff;padding:0 5px}
    .dream-shell-footer{padding:18px 12px;text-align:center;color:#a99cbd;border-top:1px solid #ffffff20;font-size:12px;background:#17152d}
    .dream-top-button{position:fixed;right:16px;bottom:18px;z-index:900;width:46px;height:46px;border:1px solid #e8c27b88;border-radius:50%;background:#25213f;color:#f4d28b;font-size:20px;box-shadow:0 8px 24px #0006;cursor:pointer}
    .dream-shell-toggle{display:none}
    @media(max-width:760px){.dream-shell-header{padding:8px 10px!important;min-height:0!important}.dream-shell-inner{gap:8px}.dream-shell-brand{font-size:20px}.dream-shell-toggle{display:inline-flex}.dream-shell-nav{display:none;order:3;width:100%;overflow:auto;flex-wrap:nowrap;padding:4px 0}.dream-shell-nav.open{display:flex}.dream-shell-nav a{flex:0 0 auto;white-space:nowrap;font-size:12px}.dream-shell-user{display:none}.dream-shell-right{margin-left:auto}}
  `;
  document.head.appendChild(style);
  document.querySelector('header')?.remove();
  document.querySelector('footer')?.remove();
  document.querySelector('.head')?.remove();
  const header = document.createElement('header');
  header.className = 'dream-shell-header';
  header.innerHTML = `<div class="dream-shell-inner">
    <a class="dream-shell-brand" href="/">✧ DREAMORIA</a>
    <button class="dream-shell-action dream-shell-toggle" type="button" aria-label="Toggle menu">☰</button>
    <nav class="dream-shell-nav" aria-label="Dreamoria navigation">
      <a class="${active==='home'?'active':''}" href="/">Home</a>
      <a class="${active==='manager'?'active':''}" href="/admin.html">World Manager</a>
      <a class="${active==='roleplay'?'active':''}" href="/roleplay.html">Roleplay &amp; Chat</a>
    </nav>
    <div class="dream-shell-right"><span class="dream-shell-user" id="dreamOwnerName">Owner</span><button class="dream-shell-action" id="dreamLogout" type="button">Logout ↗</button></div>
  </div>`;
  document.body.prepend(header);
  const nav=header.querySelector('.dream-shell-nav');
  header.querySelector('.dream-shell-toggle').addEventListener('click',()=>nav.classList.toggle('open'));
  header.querySelector('#dreamLogout').addEventListener('click',async()=>{try{await fetch('/api/auth/logout',{method:'POST'})}finally{location.replace('/login.html')}});
  fetch('/api/auth/status').then(r=>r.json()).then(s=>{if(!s.authenticated)location.replace('/login.html');else document.getElementById('dreamOwnerName').textContent=s.username||'Owner'}).catch(()=>location.replace('/login.html'));
  const footer=document.createElement('footer');footer.className='dream-shell-footer';footer.textContent='DREAMORIA · Dream • Explore • Conquer · Private Owner Workspace';document.body.append(footer);
  const top=document.createElement('button');top.className='dream-top-button';top.type='button';top.title='Back to top';top.setAttribute('aria-label','Back to top');top.textContent='↑';top.addEventListener('click',()=>window.scrollTo({top:0,behavior:'smooth'}));document.body.append(top);
})();
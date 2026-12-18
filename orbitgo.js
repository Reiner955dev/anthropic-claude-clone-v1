(() => {
  const base=window.ORBIT_API_BASE||"/api";
  let csrfToken=null;
  const api=(path,options={})=>fetch(base+path,{credentials:"include",...options});
  async function getCsrf() {
    const response=await api("/auth/csrf");
    if(!response.ok) throw new Error("OrbitGo no está conectado.");
    const data=await response.json(); csrfToken=data.csrfToken; return csrfToken;
  }
  function message(value,error=false) {
    const node=document.getElementById("orbitGoMessage");
    if(node){node.textContent=value;node.style.color=error?"#ff9a9a":"#8de1bd";}
  }
  function escapeText(value) {
    return String(value).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
  }
  function renderSignedIn(user) {
    const dialog=document.getElementById("accountDialog");
    dialog.innerHTML='<button class="dialog-close" data-close aria-label="Cerrar">×</button><div class="dialog-icon">OG</div><div class="eyebrow">SESIÓN ACTIVA</div><h2>Hola, '+escapeText(user.displayName)+'</h2><p>'+escapeText(user.email)+'</p><div class="notice"><b>Cuenta OrbitGo conectada</b><span>Rol actual: '+escapeText(user.role)+'. La sincronización de biblioteca se conectará en una siguiente iteración.</span></div><button class="primary-btn full" id="logoutBtn">Cerrar sesión</button>';
    dialog.showModal();
    dialog.querySelector("#logoutBtn").addEventListener("click",async()=>{
      try {
        const token=csrfToken||await getCsrf();
        const response=await api("/auth/logout",{method:"POST",headers:{"X-CSRF-Token":token}});
        if(!response.ok&&response.status!==204) throw new Error("No se pudo cerrar sesión.");
        csrfToken=null;dialog.close();
      } catch(error){alert(error.message);}
    });
  }
  function showLogin() {
    const dialog=document.getElementById("accountDialog");
    dialog.innerHTML='<button class="dialog-close" data-close aria-label="Cerrar">×</button><div class="dialog-icon">OG</div><div class="eyebrow">TU CUENTA ORBIT</div><h2>OrbitGo</h2><p>Inicia sesión o crea tu cuenta para sincronizar tu biblioteca.</p><form id="orbitGoForm"><label class="field-label">Correo electrónico<input class="form-input" name="email" type="email" autocomplete="email" required maxlength="254"></label><label class="field-label" id="nameField" hidden>Nombre visible<input class="form-input" name="displayName" autocomplete="name" minlength="2" maxlength="60"></label><label class="field-label">Contraseña<input class="form-input" name="password" type="password" autocomplete="current-password" required minlength="10" maxlength="72"></label><button class="primary-btn full" type="submit" id="authSubmit">Iniciar sesión</button></form><button class="text-btn auth-toggle" id="authToggle" type="button">¿No tienes cuenta? Crear OrbitGo</button><p id="orbitGoMessage" role="status"></p><p class="fine-print">Usa una contraseña única. OrbitGo no guarda contraseñas en texto legible.</p>';
    dialog.showModal();
    let mode="login";
    const form=dialog.querySelector("#orbitGoForm"),nameField=dialog.querySelector("#nameField"),submit=dialog.querySelector("#authSubmit");
    dialog.querySelector("#authToggle").addEventListener("click",()=>{
      mode=mode==="login"?"register":"login";
      nameField.hidden=mode!=="register";
      form.elements.password.autocomplete=mode==="register"?"new-password":"current-password";
      submit.textContent=mode==="register"?"Crear cuenta":"Iniciar sesión";
      dialog.querySelector("#authToggle").textContent=mode==="register"?"Ya tengo cuenta":"¿No tienes cuenta? Crear OrbitGo";
    });
    form.addEventListener("submit",async event=>{
      event.preventDefault();submit.disabled=true;message("Conectando con OrbitGo...");
      try {
        const token=await getCsrf();
        const body={email:form.elements.email.value,password:form.elements.password.value};
        if(mode==="register") body.displayName=form.elements.displayName.value;
        const response=await api("/auth/"+mode,{method:"POST",headers:{"Content-Type":"application/json","X-CSRF-Token":token},body:JSON.stringify(body)});
        const data=await response.json();
        if(!response.ok) throw new Error(data.error||"No se pudo completar la solicitud.");
        csrfToken=data.csrfToken||token;renderSignedIn(data.user);
      } catch(error){message(error.message+" Comprueba que Orbit Cloud esté configurado.",true);}
      finally{submit.disabled=false;}
    });
  }
  document.addEventListener("DOMContentLoaded",()=>{
    const button=document.getElementById("accountBtn");
    if(button) button.onclick=async()=>{
      showLogin();
      try {
        const response=await api("/auth/me");
        if(response.ok){const data=await response.json();if(data.user)renderSignedIn(data.user);}
      } catch(_){message("Orbit Cloud todavía no está conectado.",true);}
    };
  });
  window.OrbitAPI={base,api,getCsrf};
})();

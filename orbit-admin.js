(() => {
  document.addEventListener("submit",async event=>{
    const form=event.target;
    if(form.id!=="apkUploadForm") return;
    event.preventDefault();
    const status=document.getElementById("uploadStatus");
    const button=form.querySelector("button[type=submit]");
    button.disabled=true;status.textContent="Preparando carga segura...";
    try {
      const token=await window.OrbitAPI.getCsrf();
      const response=await window.OrbitAPI.api("/admin/apps/upload",{method:"POST",headers:{"X-CSRF-Token":token},body:new FormData(form)});
      const result=await response.json();
      if(!response.ok) throw new Error(result.error||"No se pudo cargar el APK.");
      status.textContent="APK recibido y enviado a cuarentena. Aún no está publicado.";
      form.reset();
    } catch(error) {
      status.textContent=error.message+" Se requiere sesión publisher/admin y Orbit Cloud configurado.";
    } finally {button.disabled=false;}
  });
})();

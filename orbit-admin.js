(() => {
  const escapeHtml=value=>String(value??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
  async function loadUploads() {
    const target=document.getElementById("uploadsList");
    if(!target)return;
    target.textContent="Cargando envíos...";
    try {
      const response=await window.OrbitAPI.api("/admin/uploads");
      const data=await response.json();
      if(!response.ok)throw new Error(data.error||"No se pudieron cargar los envíos.");
      if(!data.uploads.length){target.innerHTML='<div class="empty-state"><b>No hay APK enviados</b>Los archivos nuevos aparecerán aquí después de pasar a cuarentena.</div>';return;}
      target.innerHTML=data.uploads.map(item=>{
        const canReview=data.canReview&&item.scan_status==="clean"&&item.review_status==="pending_review";
        const canRetry=data.canReview&&item.scan_status==="unavailable"&&item.review_status==="quarantined";
        return '<article class="upload-row"><div><b>'+escapeHtml(item.title)+'</b><small>'+escapeHtml(item.package_name)+' · '+escapeHtml(item.version_name)+'</small><small>Escaneo: '+escapeHtml(item.scan_status)+' · Revisión: '+escapeHtml(item.review_status)+'</small><small>SHA-256: '+escapeHtml(item.sha256||"Pendiente")+'</small></div>'+(canReview?'<div class="review-actions"><button data-review="approved" data-id="'+escapeHtml(item.id)+'">Aprobar</button><button data-review="rejected" data-id="'+escapeHtml(item.id)+'">Rechazar</button></div>':canRetry?'<div class="review-actions"><button data-retry="'+escapeHtml(item.id)+'">Reintentar análisis</button></div>':'')+'</article>';
      }).join("");
    } catch(error) { target.innerHTML='<div class="empty-state"><b>Panel de revisión no disponible</b>'+escapeHtml(error.message)+' Inicia sesión con rol publisher/admin.</div>'; }
  }
  document.addEventListener("submit",async event=>{
    const form=event.target;
    if(form.id!=="apkUploadForm")return;
    event.preventDefault();
    const status=document.getElementById("uploadStatus");
    const button=form.querySelector("button[type=submit]");
    button.disabled=true;status.textContent="Preparando carga segura...";
    try {
      const token=await window.OrbitAPI.getCsrf();
      const response=await window.OrbitAPI.api("/admin/apps/upload",{method:"POST",headers:{"X-CSRF-Token":token},body:new FormData(form)});
      const result=await response.json();
      if(!response.ok)throw new Error(result.error||"No se pudo cargar el APK.");
      status.textContent="APK recibido y enviado a cuarentena. Aún no está publicado.";
      form.reset();loadUploads();
    } catch(error) {status.textContent=error.message+" Se requiere sesión publisher/admin y Orbit Cloud configurado.";}
    finally{button.disabled=false;}
  });
  document.addEventListener("click",async event=>{
    if(event.target.id==="refreshUploads"){loadUploads();return;}
    const retry=event.target.closest("[data-retry]");
    if(retry){
      retry.disabled=true;
      try{
        const token=await window.OrbitAPI.getCsrf();
        const response=await window.OrbitAPI.api("/admin/uploads/"+encodeURIComponent(retry.dataset.retry)+"/retry",{method:"POST",headers:{"X-CSRF-Token":token}});
        const result=await response.json();
        if(!response.ok)throw new Error(result.error||"No se pudo reintentar el análisis.");
        loadUploads();
      }catch(error){alert(error.message);retry.disabled=false;}
      return;
    }
    const button=event.target.closest("[data-review]");
    if(!button)return;
    button.disabled=true;
    try{
      const token=await window.OrbitAPI.getCsrf();
      const response=await window.OrbitAPI.api("/admin/uploads/"+encodeURIComponent(button.dataset.id)+"/review",{
        method:"PATCH",headers:{"Content-Type":"application/json","X-CSRF-Token":token},
        body:JSON.stringify({decision:button.dataset.review,note:"Reviewed in Orbit Admin"})
      });
      const result=await response.json();
      if(!response.ok)throw new Error(result.error||"No se pudo actualizar la revisión.");
      loadUploads();
    }catch(error){alert(error.message);button.disabled=false;}
  });
  document.addEventListener("click",event=>{if(event.target.closest('[data-view="publish"]'))setTimeout(loadUploads,0);});
})();

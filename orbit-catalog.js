(() => {
  const apiBase=()=>window.ORBIT_API_BASE||"/api";
  const page=document.getElementById("page");
  if(!page)return;
  let loading=false;
  async function renderCloudCatalog(){
    if(loading||document.getElementById("orbitCloudCatalog"))return;
    loading=true;
    let apps=[];
    try{
      const response=await fetch(apiBase()+"/apps",{credentials:"include"});
      if(!response.ok){loading=false;return;}
      const data=await response.json();
      apps=Array.isArray(data.apps)?data.apps:[];
    }catch(_){loading=false;return;}
    loading=false;
    if(!apps.length)return;
    const section=document.createElement("section");
    section.id="orbitCloudCatalog";
    section.className="section-block cloud-catalog";
    const heading=document.createElement("div");
    heading.className="section-heading";
    const title=document.createElement("div");
    title.innerHTML='<div class="eyebrow">ORBIT CLOUD</div><h2>Aplicaciones <span>publicadas</span></h2>';
    heading.appendChild(title);section.appendChild(heading);
    const grid=document.createElement("div");grid.className="app-grid";
    for(const item of apps){
      const card=document.createElement("article");card.className="app-card";
      const name=document.createElement("h3");name.textContent=item.title;
      const pkg=document.createElement("div");pkg.className="developer";pkg.textContent=item.package_name;
      const desc=document.createElement("p");desc.textContent=item.description||"Aplicación aprobada por Orbit Store.";
      const versionId=document.createElement("small");versionId.className="developer";versionId.textContent="ID de versión: "+item.version_id;
      const meta=document.createElement("div");meta.className="app-meta";
      const version=document.createElement("strong");version.textContent="v"+item.version_name;
      const size=document.createElement("span");size.textContent=Math.max(1,Math.ceil(Number(item.file_size)/1048576))+" MB";
      meta.append(version,size);
      const download=document.createElement("button");download.className="primary-btn";download.textContent="Descargar APK";
      const status=document.createElement("p");status.className="fine-print";status.setAttribute("aria-live","polite");
      download.addEventListener("click",async()=>{
        download.disabled=true;status.textContent="Solicitando enlace de descarga temporal...";
        try{
          const response=await fetch(apiBase()+"/apps/"+encodeURIComponent(item.version_id)+"/download",{credentials:"include"});
          const result=await response.json();
          if(!response.ok)throw new Error(result.error||"Descarga no disponible");
          const parsed=new URL(result.url);
          if(parsed.protocol!=="https:"&&parsed.hostname!=="localhost"&&parsed.hostname!=="127.0.0.1")throw new Error("El enlace de descarga no usa HTTPS.");
          const link=document.createElement("a");link.href=result.url;link.target="_blank";link.rel="noopener noreferrer";link.textContent="Abrir descarga";
          status.textContent="SHA-256: "+result.sha256+" · Válido "+result.expiresInSeconds+" segundos. ";
          status.appendChild(link);
        }catch(error){status.textContent=error.message;}
        finally{download.disabled=false;}
      });
      card.append(name,pkg,versionId,desc,meta,download,status);grid.appendChild(card);
    }
    section.appendChild(grid);
    page.appendChild(section);
  }
  const observer=new MutationObserver(()=>renderCloudCatalog());
  observer.observe(page,{childList:true});
  renderCloudCatalog();
})();

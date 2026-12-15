// Arnés del recorrido: deja arbol-de-decision.html en el estado de cada paso, según el fragmento de la URL (#p01…#p16,
// #zip y los paquetes que se vuelven a exportar: #zip-renovado, #zip-amenazas, #zip-ineficaz, #zip-eficaz y
// #zip-ataques). Lo inyecta construir_recorrido.py; no forma parte de la página publicada.
// Las huellas SHA-256 son las de los documentos de ejemplo que crea recorrido.sh: si cambias su texto, cámbialas aquí.
// #p15 y los paquetes desde #zip-amenazas llevan después de «:» el modelo de amenazas aprobado, en base64url (su huella
// la calcula el árbol); #zip-ataques lleva además, tras otro «:», su versión 1.1.

window.HOY_PRUEBA = "2026-12-12";
(function () {
  const [paso, ...datos] = location.hash.slice(1).split(":");
  const bytesDe = b64 => Uint8Array.from(atob(b64.replace(/-/g, "+").replace(/_/g, "/")), c => c.charCodeAt(0));
  const R = { uso: "prod", desarrollo: "ambos", datos: "si", paises: ["UE", "CO"], rol: "proveedor", prohibido: "no",
    altoRiesgo: "no", transparencia: ["chat"], gpai: "no", sector: ["finanzas"], contrato: ["27001"], demostrar: "certificar", iso27001: "si" };
  const SDLC = { c825: "parcial", marco: "ssdf", c826: "no", tipoApp: ["web", "datos"], c827: "escritos", amenazas: "no",
    c828: ["sast"], bloquea: "avisan", c829: ["authz"], fallas: "no", c830: ["contratistas", "ia"], c831: "parcial",
    secretos: "variables", c832: "prLibre", migraciones: "inmutables", c833: "sinteticos", c834: "na", soa: "no" };
  const HUELLA = "3d76ae5c1b4a0c4a5c46ca1c85d568f8cdbd765ce16cfbcbde22f16bc17d3d2a";
  const main = (parcial, actual) => { Object.keys(respuestas).forEach(k => delete respuestas[k]); Object.assign(respuestas, parcial); estado.actual = actual; };
  const ocultar = (...sel) => sel.forEach(s => {
    if (s === ".intro") { const e = document.querySelector("#plan .intro"); if (e) e.style.display = "none"; return; }
    if (s === ".sec-tit:first-of-type") { document.querySelectorAll("#plan .sec-tit").forEach(e => { if (/diez controles/i.test(e.textContent)) e.style.display = "none"; }); return; }
    document.querySelectorAll(s).forEach(e => { e.style.display = "none"; });
  });
  const tarea = (plan, nodo, i = 0) => {
    const p = hojaDeRuta(aplicables()).find(x => x.id === plan);
    return decisiones(p, aplicables()).find(d => d.n.id === nodo).items.filter(x => x.tipo !== "alerta")[i].id;
  };
  const soloDecisiones = (...ids) => {
    const vis = ids.map(id => document.querySelector(`[data-evid="${id}"]`).closest(".decision"));
    document.querySelectorAll("#plan .decision").forEach(d => { if (!vis.includes(d)) d.style.display = "none"; });
  };
  const evidenciasBase = () => {
    estado.evidencias[tarea("sdlc", "c825")] = { tipo: "documento", ubicacion: "cumplimiento/documentos/ciclo-desarrollo-seguro.md", prueba: "",
      responsable: "Líder técnico", aprobado_por: "CISO", fecha: "2026-12-10", revisar_antes_de: "2027-12-10", sha256: HUELLA, notas: "Aprobado en el PR #12." };
    estado.evidencias[tarea("sdlc", "c833")] = { tipo: "ejecucion-ci", ubicacion: ".github/workflows/cumplimiento.yml", prueba: "https://github.com/ORGANIZACION/REPOSITORIO/actions/runs/1",
      responsable: "Líder técnico", aprobado_por: "", fecha: "2026-12-11", revisar_antes_de: "2027-06-11", sha256: "", notas: "" };
    estado.evidencias[tarea("sdlc", "c826")] = { tipo: "registro", ubicacion: "cumplimiento/documentos/revision-requisitos.md", prueba: "",
      responsable: "Seguridad", aprobado_por: "", fecha: "2026-05-30", revisar_antes_de: "2026-11-30", sha256: "", notas: "Revisión semestral." };
  };
  const conSdlc = () => { main(R, "fin"); Object.assign(sub("sdlc").r, SDLC); sub("sdlc").actual = "fin"; estado.activo = "sdlc"; };
  const conAlfabetizacion = () => {
    Object.assign(sub("alfabetizacion").r, { roles: ["operadores", "negocio"], formato: "interna", registro: "si" });
    sub("alfabetizacion").actual = "fin";
    const p = hojaDeRuta(aplicables()).find(x => x.id === "alfabetizacion");
    decisiones(p, aplicables()).flatMap(d => d.items).filter(i => i.tipo !== "alerta").forEach((i, k) => {
      estado.evidencias[i.id] = { tipo: k === 0 ? "documento" : "registro", ubicacion: k === 0 ? "cumplimiento/documentos/plan-formacion-ia.md" : "https://intranet.ejemplo/formacion/registro-2026",
        prueba: "", responsable: "Talento humano", aprobado_por: k === 0 ? "Responsable de IA" : "", fecha: "2026-12-01", revisar_antes_de: "2027-12-01",
        sha256: k === 0 ? "ecc0a5d327138fbd93e7d8b80d793cc3ed2d3f6984b51a556fc6ab0d7ff19d16" : "", notas: "" };
    });
  };

  // Eficacia: los controles solo se revisan en papel, así que el plan pide probarlos (la prueba se registra en el paso 25).
  const conEficacia = () => { sub("eficacia").r.como = "documental"; sub("eficacia").actual = "fin"; };
  // Seguridad de la IA del chatbot del ejemplo: modelo de un proveedor que responde con documentos propios (RAG).
  const SEGIA = { componentes: ["llmApi", "rag"], amenazas: "no", inyeccion: "filtro", salidas: "parcial", datos: "si", fuga: "parcial",
    suministro: "si", consumo: "no", pruebas: "ninguna", deteccion: "parcial", respuesta: "no" };
  const conSeguridadIA = () => { Object.assign(sub("seguridadIA").r, SEGIA); sub("seguridadIA").actual = "fin"; };
  // El estado del paquete del paso 13; los pasos 16 y 24 parten de él y lo vuelven a exportar.
  const conTodo = () => { conSdlc(); evidenciasBase(); conAlfabetizacion(); conEficacia(); conSeguridadIA(); };

  const formulario = (plan, id) => { estado.activo = plan; estado.abierta = id; dibujar(); return document.querySelector("form.form-ev"); };
  // Paso 16: la revisión de requisitos vencida se renueva en el formulario («Ver o renovar evidencia»): la fecha de hoy y
  // la vigencia de un registro operativo, como las escribiría quien la renueva.
  const renovar = () => {
    const id = tarea("sdlc", "c826"), f = formulario("sdlc", id), hoy = hoyISO();
    f.fecha.value = hoy; f.revisar_antes_de.value = sumarMeses(hoy, TIPOS_EVIDENCIA[f.tipo.value].meses);
    f.requestSubmit();
    if (estado.evidencias[id].fecha !== hoy) throw new Error("el formulario no guardó la renovación");
    return id;
  };
  // Paso 24: el modelo de amenazas se registra eligiendo el archivo, que es como el árbol calcula la huella. La revisión
  // es la que dice el propio documento («Próxima revisión»: cada seis meses), no la que el árbol propone para un documento.
  const tareaQueEmpieza = (plan, inicio) => {
    const p = hojaDeRuta(aplicables()).find(x => x.id === plan);
    return decisiones(p, aplicables()).flatMap(d => d.items).find(i => i.texto.startsWith(inicio)).id;
  };
  const llenarAmenazas = async bytes => {
    const id = tareaQueEmpieza("seguridadIA", "Modela las amenazas"), f = formulario("seguridadIA", id);
    const revision = new TextDecoder().decode(bytes).match(/^\| Próxima revisión \| (\d{4}-\d{2}-\d{2}) \|$/m);
    if (!revision) throw new Error("el modelo de amenazas no dice su próxima revisión");
    f.revisar_antes_de.value = revision[1];
    if (f.tipo.value !== "documento") throw new Error("el árbol no propone «Documento aprobado» para el modelo de amenazas");
    Object.entries({ responsable: "Responsable de seguridad", aprobado_por: "CISO", notas: "Asistente de clientes (modelo de un proveedor con RAG)." })
      .forEach(([k, v]) => { f[k].value = v; });
    // Al renovar, el formulario trae la huella anterior: se vacía para esperar la del archivo nuevo.
    f.sha256.value = "";
    const dt = new DataTransfer(); dt.items.add(new File([bytes], "modelo-amenazas-ia.md", { type: "text/markdown" }));
    f.archivo.files = dt.files; f.archivo.dispatchEvent(new Event("change"));
    for (let k = 0; k < 50 && !f.sha256.value; k++) await new Promise(r => setTimeout(r, 20));
    if (!f.sha256.value) throw new Error("el árbol no calculó la huella del modelo de amenazas");
    return { id, f };
  };
  const registrarAmenazas = async bytes => {
    const { id, f } = await llenarAmenazas(bytes);
    const huella = f.sha256.value;
    f.requestSubmit();
    if (estado.evidencias[id]?.sha256 !== huella) throw new Error("el formulario no guardó el modelo de amenazas");
  };
  // Paso 28: la ejecución del CI con los casos de ataque, en la tarea que los pide (el árbol propone «Ejecución del CI»).
  const tareaCasos = () => tareaQueEmpieza("seguridadIA", "Agrega casos de inyección directa e indirecta");
  const registrarCasos = () => {
    const id = tareaCasos(), f = formulario("seguridadIA", id);
    if (f.tipo.value !== "ejecucion-ci") throw new Error("el árbol no propone «Ejecución del CI» para los casos de ataque");
    Object.entries({ ubicacion: "pruebas/test_ataques_ia.py", prueba: "https://github.com/ORGANIZACION/REPOSITORIO/actions/runs/2",
      responsable: "Líder técnico", notas: "Casos de inyección directa e indirecta con un modelo que siempre obedece (el peor caso)." })
      .forEach(([k, v]) => { f[k].value = v; });
    f.requestSubmit();
    if (estado.evidencias[id]?.ubicacion !== "pruebas/test_ataques_ia.py") throw new Error("el formulario no guardó los casos de ataque");
  };
  // Pasos 25 y 26: la prueba de eficacia del escáner de secretos, primero ineficaz y después, sobre la misma tarea
  // («Ver o renovar evidencia»), eficaz. La verifica alguien distinto del responsable del control.
  const registrarEficacia = resultado => {
    const id = tarea("eficacia", "como"), f = formulario("eficacia", id);
    Object.entries({ tipo: "prueba-eficacia", ubicacion: "cumplimiento/documentos/prueba-eficacia-secretos.md", responsable: "Líder técnico",
      verificado_por: "Auditoría interna", resultado, notas: "Control crítico: escáner de secretos en el CI." }).forEach(([k, v]) => { f[k].value = v; });
    f.requestSubmit();
    if (estado.evidencias[id]?.resultado !== resultado) throw new Error("el formulario no guardó la prueba de eficacia " + resultado);
    return id;
  };
  const exportar = async () => {
    const buf = new Uint8Array(await zip(archivosPaquete()).arrayBuffer());
    let bin = ""; for (const b of buf) bin += String.fromCharCode(b);
    const pre = document.createElement("pre"); pre.id = "zip64"; pre.textContent = btoa(bin); document.body.appendChild(pre);
  };
  const enSerie = fn => fn().catch(e => { document.title = "EXC " + e.message; });

  switch (paso) {
    case "p01": main({}, "uso"); dibujar(); break;
    case "p02": main({ uso: "prod", desarrollo: "ambos", datos: "si", paises: ["UE", "CO"] }, "paises"); dibujar(); break;
    case "p03": main(R, "fin"); dibujar(); ocultar("#hoja-de-ruta"); break;
    case "p04": main(R, "fin"); estado.activo = "sdlc"; dibujar(); ocultar("header", "main"); break;
    case "p05": {
      main(R, "fin"); estado.activo = "sdlc";
      const r = sub("sdlc").r; ["c825", "marco", "c826", "tipoApp", "c827", "amenazas"].forEach(k => { r[k] = SDLC[k]; });
      r.c828 = ["sast", "sca"]; sub("sdlc").actual = "c828"; dibujar(); ocultar("header", "main"); break;
    }
    case "p06": conSdlc(); dibujar(); ocultar("header", "main"); break;
    case "p07": {
      conSdlc(); dibujar(); ocultar("header", "main", ".ruta-cab", ".controles", ".sec-tit:first-of-type", ".intro");
      const id = tarea("sdlc", "c825"); soloDecisiones(id);
      document.querySelector(`[data-evid="${id}"]`).closest("li").querySelector("details").open = true; break;
    }
    case "p08": {
      conSdlc(); const id = tarea("sdlc", "c825"); estado.abierta = id; dibujar();
      const f = document.querySelector("form.form-ev");
      Object.entries({ tipo: "documento", ubicacion: "cumplimiento/documentos/ciclo-desarrollo-seguro.md", responsable: "Líder técnico", aprobado_por: "", sha256: "" })
        .forEach(([k, v]) => { f[k].value = v; });
      f.requestSubmit();
      ocultar("header", "main", ".ruta-cab", ".controles", ".sec-tit:first-of-type", ".intro"); soloDecisiones(id); break;
    }
    case "p09": {
      conSdlc(); evidenciasBase(); delete estado.evidencias[tarea("sdlc", "c826")]; dibujar();
      ocultar("header", "main", ".ruta-cab", ".intro"); soloDecisiones(tarea("sdlc", "c825"), tarea("sdlc", "c833")); break;
    }
    case "p10": {
      conSdlc(); evidenciasBase(); dibujar();
      ocultar("header", "main", ".ruta-cab", ".intro", ".controles", ".sec-tit:first-of-type"); soloDecisiones(tarea("sdlc", "c826")); break;
    }
    case "p11": conSdlc(); conAlfabetizacion(); estado.activo = "alfabetizacion"; dibujar(); ocultar("header", "main"); break;
    case "p12": conSdlc(); conSeguridadIA(); estado.activo = "seguridadIA"; dibujar(); ocultar("header", "main"); break;
    case "p13": {
      // La prueba de eficacia del paso 25, registrada en el formulario del árbol.
      conSdlc(); conEficacia(); estado.activo = "eficacia";
      // Para la captura, el resto del subárbol respondido con la primera opción: así el plan se ve terminado.
      const ef = sub("eficacia").r;
      Object.assign(ef, { frecuencia: "trimestral", independencia: "otraArea" });   // como en la historia: Auditoría interna, cada 3 meses
      for (const n of PLANES.eficacia.arbol) if (!(n.id in ef) && subAplica(n, ef, aplicables())) ef[n.id] = n.tipo === "varios" ? [n.ops[0].v] : n.ops[0].v;
      const id = registrarEficacia("ineficaz");
      ocultar("header", "main", ".ruta-cab", ".intro"); soloDecisiones(id); break;
    }
    case "p14": {
      conTodo(); const id = renovar();
      ocultar("header", "main", ".ruta-cab", ".intro", ".controles", ".sec-tit:first-of-type"); soloDecisiones(id); break;
    }
    case "p15": enSerie(async () => {
      conTodo(); renovar(); const { id } = await llenarAmenazas(bytesDe(datos[0]));
      ocultar("header", "main", ".ruta-cab", ".controles", ".sec-tit:first-of-type", ".intro"); soloDecisiones(id);
    }); break;
    case "p16": {
      // Paso 27: de dónde sale la plantilla de casos de ataque (la ficha de la tarea que los pide).
      conTodo(); estado.activo = "seguridadIA"; dibujar();
      const id = tareaCasos();
      ocultar("header", "main", ".ruta-cab", ".controles", ".sec-tit:first-of-type", ".intro"); soloDecisiones(id);
      document.querySelector(`[data-evid="${id}"]`).closest("li").querySelector("details").open = true; break;
    }
    case "zip": conTodo(); dibujar(); enSerie(exportar); break;
    case "zip-renovado": conTodo(); renovar(); enSerie(exportar); break;
    // Cada paquete reexportado lleva todo lo registrado antes: el repositorio toma de él el registro completo.
    case "zip-amenazas": case "zip-ineficaz": case "zip-eficaz": case "zip-ataques": enSerie(async () => {
      conTodo(); renovar(); await registrarAmenazas(bytesDe(datos[0]));
      if (paso !== "zip-amenazas") registrarEficacia("ineficaz");
      if (paso === "zip-eficaz" || paso === "zip-ataques") registrarEficacia("eficaz");
      if (paso === "zip-ataques") { registrarCasos(); await registrarAmenazas(bytesDe(datos[1])); }
      await exportar();
    }); break;
  }
})();

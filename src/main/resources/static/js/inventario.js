/* ===== CUS-03/05 stock y alertas · CUS-04 merma · CUS-06 abastecimiento · CUS-07 movimientos ===== */
const ESTADO_TAG = {PENDIENTE: 'warn', APROBADO: 'ok', RECIBIDO: 'ok', RECHAZADO: 'err', CANCELADO: ''};

async function viewStock() {
  const rows = await get('/api/almacen/stock');
  $('#main').innerHTML = `<div class="card"><h2>Inventario de ${esc(state.user.sedeNombre || '')}</h2>
    <p class="muted">Stock actualizado automáticamente por ventas, mermas y movimientos.</p>
    <div class="tbl-wrap"><table><tr><th>Código</th><th>Insumo</th><th class="r">Stock</th><th>Unidad</th><th class="r">Mínimo</th><th class="r">Óptimo</th><th>Estado</th></tr>
    ${rows.map(r => `<tr class="${r.en_alerta ? 'alerta' : ''}"><td>${esc(r.codigo)}</td><td>${esc(r.nombre)}</td><td class="r">${num(r.stock_actual)}</td><td>${esc(r.unidad_medida)}</td>
      <td class="r">${num(r.stock_minimo)}</td><td class="r">${num(r.stock_optimo)}</td>
      <td>${r.en_alerta ? '<span class="tag err">Alerta de Stock Crítico</span>' : '<span class="tag ok">Normal</span>'}</td></tr>`).join('')}
    </table></div></div>`;
}

async function viewAlertas() { state.alertas = await get('/api/alertas'); pintarAlertas(); }
function pintarAlertas() {
  const a = state.alertas || [];
  const b = $('#b-alertas'); if (b) { b.textContent = a.length; b.hidden = !a.length; }
  const cocina = state.user.rol === 'COCINA';
  const puedeRevisar = ['COCINA', 'ALMACEN'].includes(state.user.rol);
  $('#main').innerHTML = `<div class="card"><h2>Alertas de stock crítico</h2>
    ${a.length ? a.map(x => `<div class="alert err"><b>${esc(x.insumo)}</b>: quedan ${num(x.stock_detectado)} ${esc(x.unidad_medida)}
      (óptimo sugerido ${num(x.stock_optimo_sugerido)}) · ${fdate(x.fecha_generacion)} · <span class="tag warn">Pendiente de revisión</span>
      <div style="margin-top:6px">${puedeRevisar ? `<button class="btn small" onclick="revisarAlerta(${x.id_alerta})">Marcar como leída</button>` : ''}
      ${cocina ? ` <button class="btn small sec" onclick="pedirDesdeAlerta(${x.id_insumo},${Math.max(0, x.stock_optimo_sugerido - x.stock_detectado)})">Pedir a planta central</button>` : ''}</div></div>`).join('')
      : '<p class="alert ok">No hay alertas pendientes.</p>'}
    <p class="muted">Se actualiza automáticamente cada 15 segundos.</p></div>`;
}
async function revisarAlerta(id) { await run(async () => { await post('/api/alertas/' + id + '/revisar'); toast('Alerta revisada', 'ok'); viewAlertas(); }); }
function pedirDesdeAlerta(idInsumo, cant) { state.prefill = {idInsumo, cantidad: cant}; go('pedidos'); }

async function viewMerma() {
  const [ins, rec] = await Promise.all([get('/api/insumos'), get('/api/mermas/recientes')]);
  $('#main').innerHTML = `<div class="grid2"><div class="card"><h2>Registrar merma</h2>
    <label>Insumo <select id="m-ins">${opts(ins, 'id_insumo', r => `${r.nombre} (${r.unidad_medida})`)}</select></label>
    <label>Cantidad a dar de baja <input id="m-cant" type="number" min="0" step="0.001"></label>
    <label>Motivo <select id="m-mot"><option value="CADUCIDAD">Caducidad</option><option value="DESPERDICIO">Desperdicio</option><option value="OTROS">Otros</option></select></label>
    <label>Comentario (opcional, máx. 100) <input id="m-com" maxlength="100"></label>
    <button class="btn" onclick="guardarMerma()">Guardar registro</button></div>
    <div class="card"><h2>Últimas mermas de la sede</h2><div class="tbl-wrap"><table><tr><th>Fecha</th><th>Insumo</th><th class="r">Cant.</th><th>Motivo</th><th class="r">Costo</th></tr>
    ${rec.map(r => `<tr><td>${fdate(r.fecha_hora)}</td><td>${esc(r.insumo)}</td><td class="r">${num(r.cantidad)} ${esc(r.unidad_medida)}</td><td>${esc(r.motivo)}</td><td class="r">${money(r.costo_total)}</td></tr>`).join('')
      || '<tr><td colspan="5" class="muted">Sin registros</td></tr>'}</table></div></div></div>`;
}
async function guardarMerma() {
  await run(async () => {
    try {
      await post('/api/mermas', {idInsumo: Number($('#m-ins').value), cantidad: Number($('#m-cant').value),
        motivo: $('#m-mot').value, comentario: $('#m-com').value});
      toast('Registro de merma guardado con éxito', 'ok'); viewMerma();
    } catch (e) { if (e.status === 409 && e.data.stockActual !== undefined) toast(e.message + ` (stock actual: ${num(e.data.stockActual)})`, 'err'); else throw e; }
  });
}

async function viewMovimientos() {
  const [ins, hist] = await Promise.all([get('/api/insumos'), get('/api/almacen/movimientos')]);
  $('#main').innerHTML = `<div class="grid2"><div class="card"><h2>Registrar movimiento</h2>
    <label>Tipo <select id="mv-tipo" onchange="subtiposMov()"><option value="INGRESO">Ingreso</option><option value="SALIDA">Salida</option></select></label>
    <label>Detalle <select id="mv-sub"></select></label>
    <label>Insumo <select id="mv-ins">${opts(ins, 'id_insumo', r => `${r.nombre} (${r.unidad_medida})`)}</select></label>
    <label>Cantidad <input id="mv-cant" type="number" min="0" step="0.001"></label>
    <label>Documento de referencia <input id="mv-doc" maxlength="60" placeholder="Guía, factura, OC…"></label>
    <button class="btn" onclick="guardarMov()">Registrar movimiento</button></div>
    <div class="card"><h2>Historial reciente</h2><div class="tbl-wrap"><table><tr><th>Fecha</th><th>Insumo</th><th>Tipo</th><th class="r">Cant.</th><th class="r">Stock</th></tr>
    ${hist.map(h => `<tr><td>${fdate(h.fecha_hora)}</td><td>${esc(h.insumo)}</td><td>${esc(h.tipo_movimiento)}${h.subtipo_movimiento ? ' · ' + esc(h.subtipo_movimiento) : ''}</td>
      <td class="r">${num(h.cantidad)}</td><td class="r">${num(h.stock_resultante)}</td></tr>`).join('')}</table></div></div></div>`;
  subtiposMov();
}
function subtiposMov() {
  const ing = $('#mv-tipo').value === 'INGRESO';
  $('#mv-sub').innerHTML = (ing ? [['COMPRA', 'Compra'], ['DEVOLUCION', 'Devolución'], ['AJUSTE', 'Ajuste']]
    : [['TRASLADO', 'Traslado'], ['CONSUMO_INTERNO', 'Consumo interno'], ['AJUSTE', 'Ajuste']]).map(s => `<option value="${s[0]}">${s[1]}</option>`).join('');
}
async function guardarMov() {
  await run(async () => {
    await post('/api/almacen/movimientos', {tipo: $('#mv-tipo').value, subtipo: $('#mv-sub').value, idInsumo: Number($('#mv-ins').value),
      cantidad: Number($('#mv-cant').value), documento: $('#mv-doc').value});
    toast('Movimiento registrado', 'ok'); viewMovimientos();
  });
}

let pedItems = [];
async function viewPedidos() {
  const u = state.user;
  if (u.rol === 'ALMACEN' && u.plantaCentral) return viewPedidosCentral();
  const [mis, ins] = await Promise.all([get('/api/pedidos/mis'), get('/api/insumos')]);
  state.insumos = ins;
  let nuevo = '';
  if (u.rol === 'COCINA') {
    if (state.prefill) { pedItems = [{idInsumo: state.prefill.idInsumo, cantidad: Number(state.prefill.cantidad) || 1}]; state.prefill = null; }
    nuevo = `<div class="card"><h2>Nuevo pedido a planta central</h2>
      <div class="row"><label>Insumo <select id="pd-ins">${opts(ins, 'id_insumo', r => `${r.nombre} (${r.unidad_medida})`)}</select></label>
      <label>Cantidad <input id="pd-cant" type="number" min="0" step="0.001"></label>
      <button class="btn" onclick="addPedItem()">Agregar</button></div><div id="pd-items"></div></div>`;
  }
  $('#main').innerHTML = `${nuevo}<div class="card"><h2>${u.rol === 'ALMACEN' ? 'Pedidos de mi sede' : 'Mis pedidos'}</h2>
    <div class="tbl-wrap"><table><tr><th>Código</th><th>Fecha</th><th>Estado</th><th>Ítems</th><th>Orden despacho</th><th></th></tr>
    ${mis.map(p => `<tr><td>${esc(p.numero_pedido)}</td><td>${fdate(p.fecha_solicitud)}</td><td><span class="tag ${ESTADO_TAG[p.estado_pedido] || ''}">${esc(p.estado_pedido)}</span>
      ${p.motivo_rechazo ? '<br><small>' + esc(p.motivo_rechazo) + '</small>' : ''}</td><td>${p.items}</td><td>${esc(p.numero_despacho || '')}</td>
      <td><button class="btn small sec" onclick="detallePedido(${p.id_pedido_abast})">Ver</button>
      ${u.rol === 'COCINA' && p.estado_pedido === 'PENDIENTE' ? ` <button class="btn small sec" onclick="cancelarPedido(${p.id_pedido_abast})">Cancelar</button>` : ''}
      ${u.rol === 'ALMACEN' && p.estado_pedido === 'APROBADO' ? ` <button class="btn small ok" onclick="recibirPedido(${p.id_pedido_abast})">Registrar recepción</button>` : ''}</td></tr>`).join('')
      || '<tr><td colspan="6" class="muted">Sin pedidos</td></tr>'}</table></div></div>`;
  if (u.rol === 'COCINA') pintarPedItems();
}
function addPedItem() {
  const id = Number($('#pd-ins').value), c = Number($('#pd-cant').value);
  if (!(c > 0)) return toast('Ingrese una cantidad mayor a cero', 'err');
  const l = pedItems.find(x => x.idInsumo === id);
  if (l) l.cantidad += c; else pedItems.push({idInsumo: id, cantidad: c});
  $('#pd-cant').value = ''; pintarPedItems();
}
function pintarPedItems() {
  const ins = state.insumos || [];
  $('#pd-items').innerHTML = pedItems.length ? `<table>${pedItems.map((l, i) => {
    const n = ins.find(x => x.id_insumo === l.idInsumo) || {};
    return `<tr><td>${esc(n.nombre)}</td><td class="r">${num(l.cantidad)} ${esc(n.unidad_medida)}</td><td><button class="btn small sec" onclick="quitarPedItem(${i})">Quitar</button></td></tr>`;
  }).join('')}</table><button class="btn" onclick="enviarPedido()">Enviar pedido</button>` : '<p class="muted">Agregue los insumos que necesita su sede.</p>';
}
function quitarPedItem(i) { pedItems.splice(i, 1); pintarPedItems(); }
async function enviarPedido() {
  await run(async () => { const r = await post('/api/pedidos', {items: pedItems}); pedItems = []; toast('Pedido ' + r.codigo + ' enviado', 'ok'); viewPedidos(); });
}
async function cancelarPedido(id) { await run(async () => { await post('/api/pedidos/' + id + '/cancelar'); toast('Pedido cancelado', 'ok'); viewPedidos(); }); }
async function recibirPedido(id) {
  if (!confirm('¿Confirmar la llegada del pedido? Se sumará el stock a su sede.')) return;
  await run(async () => { const r = await post('/api/pedidos/' + id + '/recibir'); toast(r.mensaje, 'ok'); viewPedidos(); });
}
async function viewPedidosCentral() {
  const rows = await get('/api/pedidos/recibidos');
  $('#main').innerHTML = `<div class="card"><h2>Pedidos recibidos (planta central)</h2><div class="tbl-wrap"><table>
    <tr><th>Código</th><th>Sede</th><th>Solicitante</th><th>Fecha</th><th>Estado</th><th>Ítems</th><th></th></tr>
    ${rows.map(p => `<tr><td>${esc(p.numero_pedido)}</td><td>${esc(p.sede)}</td><td>${esc(p.solicitante)}</td><td>${fdate(p.fecha_solicitud)}</td>
      <td><span class="tag ${ESTADO_TAG[p.estado_pedido] || ''}">${esc(p.estado_pedido)}</span></td><td>${p.items}</td>
      <td><button class="btn small" onclick="detallePedido(${p.id_pedido_abast})">${p.estado_pedido === 'PENDIENTE' ? 'Revisar' : 'Ver'}</button></td></tr>`).join('')
      || '<tr><td colspan="7" class="muted">Sin pedidos</td></tr>'}</table></div></div>`;
}
async function detallePedido(id) {
  await run(async () => {
    const d = await get('/api/pedidos/' + id), p = d.pedido;
    const central = state.user.rol === 'ALMACEN' && state.user.plantaCentral;
    modal(`<h2>Pedido ${esc(p.numero_pedido)} <span class="tag ${ESTADO_TAG[p.estado_pedido] || ''}">${esc(p.estado_pedido)}</span></h2>
      <p class="muted">${esc(p.sede)} · ${fdate(p.fecha_solicitud)}${p.numero_despacho ? ' · Orden ' + esc(p.numero_despacho) : ''}</p>
      ${p.motivo_rechazo ? `<div class="alert err">Rechazado: ${esc(p.motivo_rechazo)}</div>` : ''}
      <table><tr><th>Insumo</th><th class="r">Solicitado</th>${central ? '<th class="r">Stock central</th>' : ''}</tr>
      ${d.items.map(i => `<tr><td>${esc(i.nombre)}</td><td class="r">${num(i.cantidad_solicitada)} ${esc(i.unidad_medida)}</td>
        ${central ? `<td class="r">${num(i.stock_central)} ${i.suficiente ? '' : '<span class="tag err">insuficiente</span>'}</td>` : ''}</tr>`).join('')}</table>
      ${central && p.estado_pedido === 'PENDIENTE' ? '<label>Motivo (solo si rechaza) <input id="pd-motivo" maxlength="200"></label>' : ''}
      <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Cerrar</button>
      ${central && p.estado_pedido === 'PENDIENTE' ? `<button class="btn sec" onclick="rechazarPedido(${p.id_pedido_abast})">Rechazar pedido</button><button class="btn ok" onclick="aprobarPedido(${p.id_pedido_abast})">Aprobar pedido</button>` : ''}</div>`, true);
  });
}
async function aprobarPedido(id) {
  try { const r = await post('/api/pedidos/' + id + '/aprobar'); closeModal(); toast(r.mensaje, 'ok'); viewPedidosCentral(); }
  catch (e) { toast(e.message, 'err'); }
}
async function rechazarPedido(id) {
  try { await post('/api/pedidos/' + id + '/rechazar', {motivo: $('#pd-motivo').value}); closeModal(); toast('Pedido rechazado', 'ok'); viewPedidosCentral(); }
  catch (e) { toast(e.message, 'err'); }
}

/* ===== CUS-01 Registrar venta en POS y CUS-02 Cuadre de caja ===== */
let cart = [], catalogo = [], modoDegradado = false;

async function viewPos() {
  const est = await get('/api/caja/estado');
  const main = $('#main');
  if (!est.abierto) {
    main.innerHTML = `<div class="card" style="max-width:420px"><h2>Caja cerrada</h2>
      <p class="muted">Aperture la caja de su turno para registrar ventas.</p>
      <label>Fondo inicial (S/) <input id="fondo" type="number" min="0" step="0.10" value="0"></label>
      <button class="btn big" onclick="abrirCaja()">Aperturar caja</button></div>`;
    return;
  }
  if (est.turno.en_cuadre) {
    main.innerHTML = `<div class="card"><h2>Caja en proceso de cuadre</h2>
      <p>No se pueden abrir nuevas órdenes mientras se cuenta el efectivo.</p>
      <button class="btn" onclick="go('caja')">Ir al cuadre</button>
      <button class="btn sec" onclick="cancelarCuadre()">Cancelar cuadre y seguir vendiendo</button></div>`;
    return;
  }
  const cat = await get('/api/pos/catalogo');
  catalogo = cat.productos; modoDegradado = cat.modoDegradado;
  const grupos = {};
  catalogo.forEach(p => (grupos[p.categoria] = grupos[p.categoria] || []).push(p));
  main.innerHTML = `${modoDegradado ? '<div class="alert warn">Modo degradado activo: la pasarela no está disponible. Solo se permiten ventas en efectivo (los comprobantes quedan encolados).</div>' : ''}
    ${!modoDegradado && cat.pendientesSincronizar > 0 ? `<div class="alert warn row"><span>Hay ${cat.pendientesSincronizar} comprobante(s) encolado(s) del modo degradado.</span>
      <button class="btn small" onclick="sincronizarVentas()">Sincronizar ahora</button></div>` : ''}
    <div class="pos"><div>${Object.keys(grupos).map(g => `<h3>${esc(g)}</h3><div class="prods">${grupos[g].map(p =>
      `<button class="prod" onclick="addCart(${p.id_producto})">${esc(p.nombre)}<b>${money(p.precio_venta)}</b></button>`).join('')}</div>`).join('')}
      ${catalogo.length ? '' : '<p class="muted">No hay productos activos con receta.</p>'}</div>
    <div class="card"><h2>Pedido actual</h2><div id="cart"></div></div></div>`;
  renderCart();
}
async function abrirCaja() {
  await run(async () => { await post('/api/caja/abrir', {montoInicial: Number($('#fondo').value || 0)}); toast('Caja aperturada', 'ok'); viewPos(); });
}
async function cancelarCuadre() { await run(async () => { await post('/api/caja/cuadre/cancelar'); go('pos'); }); }
async function sincronizarVentas() { await run(async () => { const r = await post('/api/pos/sincronizar'); toast(r.mensaje, 'ok'); viewPos(); }); }

function addCart(id) {
  const p = catalogo.find(x => x.id_producto === id);
  const l = cart.find(x => x.id === id);
  if (l) l.cantidad = Math.min(99, l.cantidad + 1); else cart.push({id, nombre: p.nombre, precio: Number(p.precio_venta), cantidad: 1});
  renderCart();
}
function chgQty(id, d) {
  const l = cart.find(x => x.id === id); if (!l) return;
  l.cantidad += d;
  if (l.cantidad <= 0) cart = cart.filter(x => x.id !== id);
  if (l.cantidad > 99) l.cantidad = 99;
  renderCart();
}
const cartTotal = () => cart.reduce((s, l) => s + l.precio * l.cantidad, 0);
function renderCart() {
  const c = $('#cart'); if (!c) return;
  c.innerHTML = cart.length ? `<table><tbody>${cart.map(l => `<tr><td>${esc(l.nombre)}</td>
      <td><span class="qty"><button onclick="chgQty(${l.id},-1)">−</button>${l.cantidad}<button onclick="chgQty(${l.id},1)">+</button></span></td>
      <td class="r">${money(l.precio * l.cantidad)}</td></tr>`).join('')}</tbody></table>
    <div class="total">${money(cartTotal())}</div>
    <button class="btn big ok" onclick="procesarPago()">Procesar pago</button>
    <button class="btn big sec" onclick="cancelarVenta()">Cancelar venta</button>` : '<p class="muted">Seleccione productos del catálogo.</p>';
}
function cancelarVenta() { cart = []; renderCart(); }

function procesarPago() {
  if (!cart.length) return toast('Agregue productos al pedido', 'err');
  modal(`<h2>Cobro · <span id="pg-total">${money(cartTotal())}</span></h2>
    <div class="grid3">
      <label>Canal <select id="pg-canal"><option value="MOSTRADOR">Mostrador</option><option value="TAKE_AWAY">Para llevar</option><option value="DELIVERY">Delivery</option></select></label>
      <label>Método de pago <select id="pg-metodo" onchange="cambiaMetodo()">
        <option value="EFECTIVO">Efectivo</option>
        <option value="TARJETA" ${modoDegradado ? 'disabled' : ''}>Tarjeta</option>
        <option value="BILLETERA_DIGITAL" ${modoDegradado ? 'disabled' : ''}>Billetera digital (Yape/Plin)</option></select></label>
      <label>Comprobante <select id="pg-tipo" onchange="cambiaMetodo()"><option value="BOLETA">Boleta</option><option value="FACTURA">Factura</option></select></label>
    </div>
    <div id="pg-ef"><label>Monto recibido (S/) <input id="pg-recibido" type="number" min="0" step="0.10" oninput="calcVuelto()"></label>
      <p>Vuelto: <b id="pg-vuelto">${money(0)}</b></p></div>
    <label id="pg-sim" hidden><input type="checkbox" id="pg-rech" style="width:auto"> Simular pago rechazado (solo demostración)</label>
    <div id="pg-fa" hidden class="grid2"><label>RUC <input id="pg-ruc" maxlength="11"></label><label>Razón social <input id="pg-rs"></label></div>
    <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Volver</button>
      <button class="btn ok" id="pg-ok" onclick="confirmarVenta()">Confirmar venta</button></div>`, true);
}
function cambiaMetodo() {
  const m = $('#pg-metodo').value;
  $('#pg-ef').hidden = m !== 'EFECTIVO'; $('#pg-sim').hidden = m === 'EFECTIVO';
  $('#pg-fa').hidden = $('#pg-tipo').value !== 'FACTURA';
}
function calcVuelto() {
  const v = Number($('#pg-recibido').value || 0) - cartTotal();
  $('#pg-vuelto').textContent = money(v > 0 ? v : 0);
}
async function confirmarVenta() {
  const m = $('#pg-metodo').value;
  const body = {items: cart.map(l => ({idProducto: l.id, cantidad: l.cantidad})), metodoPago: m,
    tipoComprobante: $('#pg-tipo').value, tipoVenta: $('#pg-canal').value,
    montoRecibido: m === 'EFECTIVO' ? Number($('#pg-recibido').value || 0) : null,
    clienteDoc: $('#pg-ruc').value, clienteNombre: $('#pg-rs').value, simularRechazo: !!$('#pg-rech').checked};
  $('#pg-ok').disabled = true;
  try {
    const r = await post('/api/pos/ventas', body);
    cart = []; renderCart(); mostrarTicket(r);
  } catch (e) {
    toast(e.message, 'err');
    const b = $('#pg-ok'); if (b) b.disabled = false;
    if (e.status === 409) { closeModal(); go('pos'); }
  }
}
function mostrarTicket(r) {
  modal(`<div class="ticket"><h3 style="text-align:center">🍕 PAOLO'S</h3>
    <div style="text-align:center">${esc(r.sede)} · ${esc(r.tipoVenta)}<br>${esc(r.comprobante.tipo)} ELECTRÓNICA ${esc(r.comprobante.numero)}
    ${r.comprobante.estado === 'ENCOLADO' ? '<br><b>(pendiente de sincronización)</b>' : ''}</div><hr>
    ${fdate(r.fecha)} · Cajero: ${esc(r.cajero)}<hr>
    ${r.detalle.map(l => `${l.cantidad} x ${esc(l.nombre)}<span style="float:right">${money(l.subtotalLinea)}</span><br>`).join('')}<hr>
    Subtotal<span style="float:right">${money(r.subtotal)}</span><br>
    IGV (18%)<span style="float:right">${money(r.igv)}</span><br>
    <b>TOTAL<span style="float:right">${money(r.total)}</span></b><br>
    Pago: ${esc(r.metodoPago)}
    ${r.montoRecibido != null ? `<br>Recibido<span style="float:right">${money(r.montoRecibido)}</span><br>Vuelto<span style="float:right">${money(r.vuelto)}</span>` : ''}
    <hr><div style="text-align:center">¡Gracias por su compra!</div></div>
    <div class="modal-actions no-print"><button class="btn sec" onclick="window.print()">Imprimir</button>
    <button class="btn" onclick="closeModal()">Nueva venta</button></div>`);
  toast('Venta registrada con éxito', 'ok');
}

async function viewCaja() {
  const est = await get('/api/caja/estado');
  if (!est.abierto) { $('#main').innerHTML = '<div class="card"><h2>Caja</h2><p>No tiene una caja aperturada. Aperture desde “Nueva venta”.</p></div>'; return; }
  $('#main').innerHTML = `<div class="card"><h2>Caja aperturada</h2>
    <p>Desde ${fdate(est.turno.fecha_apertura)} · Fondo inicial ${money(est.turno.monto_inicial)}</p>
    <button class="btn" onclick="iniciarCuadre()">Efectuar cuadre de caja</button></div>`;
}
async function iniciarCuadre() {
  const r = await get('/api/caja/cuadre');
  $('#main').innerHTML = `<div class="card" style="max-width:640px"><h2>Cuadre de caja</h2>
    <div class="alert warn">Las nuevas ventas están bloqueadas hasta que termine el cuadre.</div>
    <table><tr><td>Fondo inicial</td><td class="r">${money(r.fondoInicial)}</td></tr>
      <tr><td>Ventas en efectivo</td><td class="r">${money(r.ventasEfectivo)}</td></tr>
      <tr><th>Efectivo esperado en gaveta</th><th class="r">${money(r.esperadoEfectivo)}</th></tr>
      <tr><td>Tarjeta</td><td class="r">${money(r.esperadoTarjeta)}</td></tr>
      <tr><td>Billetera digital</td><td class="r">${money(r.esperadoBilletera)}</td></tr>
      <tr><th>Total ingresos del turno (${r.numeroVentas} ventas)</th><th class="r">${money(r.totalIngresos)}</th></tr></table>
    ${Number(r.pagosSinCodigoAutorizacion) > 0 ? `<div class="alert err">${r.pagosSinCodigoAutorizacion} pago(s) electrónico(s) sin código de autorización.</div>`
      : `<div class="alert ok">Pagos electrónicos verificados (${r.pagosElectronicos}).</div>`}
    <label>Efectivo contado en la gaveta (S/) <input id="cq-ef" type="number" min="0" step="0.10"></label>
    <label id="cq-j-l" hidden>Justificación del descuadre <textarea id="cq-j" maxlength="300"></textarea></label>
    <div id="cq-msg"></div>
    <div class="modal-actions"><button class="btn sec" onclick="cancelarCuadre()">Cancelar</button>
      <button class="btn ok" onclick="confirmarCuadre()">Confirmar cuadre</button></div></div>`;
}
async function confirmarCuadre() {
  const ef = $('#cq-ef').value;
  if (ef === '') return toast('Ingrese el efectivo contado', 'err');
  try {
    const r = await post('/api/caja/cuadre', {efectivoContado: Number(ef), justificacion: $('#cq-j').value});
    mostrarArqueo(r.arqueo);
  } catch (e) {
    if (e.data && e.data.requiereJustificacion) {
      $('#cq-j-l').hidden = false;
      $('#cq-msg').innerHTML = `<div class="alert err">${esc(e.message)}</div>`;
    } else toast(e.message, 'err');
  }
}
function mostrarArqueo(a) {
  modal(`<div class="ticket"><h3 style="text-align:center">ARQUEO DE CAJA</h3>
    <div style="text-align:center">${esc(a.sede)} · ${esc(a.cajero)}<br>${fdate(a.fecha_cierre)}</div><hr>
    Efectivo esperado<span style="float:right">${money(a.efectivo_esperado)}</span><br>
    Efectivo contado<span style="float:right">${money(a.efectivo_contado)}</span><br>
    <b>Diferencia<span style="float:right">${money(a.diferencia)}</span></b><br>
    Tarjeta<span style="float:right">${money(a.tarjeta_esperado)}</span><br>
    Billetera<span style="float:right">${money(a.billetera_esperado)}</span><br>
    ${a.justificacion_descuadre ? `<hr>Justificación: ${esc(a.justificacion_descuadre)}` : ''}<hr>
    <div style="text-align:center"><b>Turno cerrado con éxito</b></div></div>
    <div class="modal-actions no-print"><button class="btn sec" onclick="window.print()">Imprimir</button>
    <button class="btn" onclick="state.user=null;showLogin('Turno cerrado. Sesión finalizada')">Aceptar</button></div>`);
}

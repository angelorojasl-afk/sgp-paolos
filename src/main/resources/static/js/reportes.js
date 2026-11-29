/* ===== CUS-09 Reportes (Excel .xlsx, PDF e impresión) ===== */
let repTipo = null, repCat = {};
const REP_DEFS = {
  ventas: {label: 'Ventas', roles: ['GERENTE', 'CONTABLE']},
  rentabilidad: {label: 'Rentabilidad', roles: ['GERENTE', 'CONTABLE']},
  inventario: {label: 'Inventario', roles: ['GERENTE', 'ALMACEN', 'SUPERVISOR', 'CONTABLE']},
  mermas: {label: 'Mermas', roles: ['GERENTE', 'ALMACEN', 'SUPERVISOR', 'CONTABLE']},
};
const hoy = () => new Date().toISOString().slice(0, 10);
const haceDias = n => new Date(Date.now() - n * 864e5).toISOString().slice(0, 10);

async function viewReportes() {
  const u = state.user;
  const global = ['GERENTE', 'CONTABLE'].includes(u.rol);
  repCat.sedes = global ? await get('/api/catalogos/sedes') : [];
  repCat.productos = global ? await get('/api/catalogos/productos') : [];
  repCat.insumos = await get('/api/insumos');
  const tipos = Object.keys(REP_DEFS).filter(t => REP_DEFS[t].roles.includes(u.rol));
  repTipo = tipos.includes(repTipo) ? repTipo : tipos[0];
  $('#main').innerHTML = `<div class="card filters"><div class="row">${tipos.map(t =>
    `<button class="btn ${t === repTipo ? '' : 'sec'}" onclick="repTipo='${t}';viewReportes()">${REP_DEFS[t].label}</button>`).join('')}</div>
    <div class="row" style="margin-top:10px">
      <label>Desde <input type="date" id="f-d" value="${haceDias(29)}"></label>
      <label>Hasta <input type="date" id="f-h" value="${hoy()}"></label>
      ${global ? `<label>Sede <select id="f-sede"><option value="">Todas</option>${opts(repCat.sedes, 'id_sede', 'nombre')}</select></label>` : ''}
      ${['ventas', 'rentabilidad'].includes(repTipo) ? `<label>Producto <select id="f-prod"><option value="">Todos</option>${opts(repCat.productos, 'id_producto', 'nombre')}</select></label>` : ''}
      ${repTipo === 'ventas' ? '<label>Pago <select id="f-met"><option value="">Todos</option><option>EFECTIVO</option><option>TARJETA</option><option value="BILLETERA_DIGITAL">BILLETERA DIGITAL</option></select></label>' : ''}
      ${['inventario', 'mermas'].includes(repTipo) ? `<label>Insumo <select id="f-ins"><option value="">Todos</option>${opts(repCat.insumos, 'id_insumo', 'nombre')}</select></label>` : ''}
      ${repTipo === 'mermas' ? '<label>Motivo <select id="f-mot"><option value="">Todos</option><option value="CADUCIDAD">Caducidad</option><option value="DESPERDICIO">Desperdicio</option><option value="OTROS">Otros</option></select></label>' : ''}
      <button class="btn" onclick="generarReporte()">Generar reporte</button></div></div>
    <div id="rep-out"></div>`;
}
function qs() {
  const p = new URLSearchParams();
  const m = {desde: '#f-d', hasta: '#f-h', idSede: '#f-sede', idProducto: '#f-prod', metodo: '#f-met', idInsumo: '#f-ins', motivo: '#f-mot'};
  for (const k in m) { const e = $(m[k]); if (e && e.value) p.set(k, e.value); }
  return p.toString();
}
async function generarReporte() {
  await run(async () => {
    const r = await get(`/api/reportes/${repTipo}?${qs()}`);
    const out = $('#rep-out');
    if (r.sinDatos) { out.innerHTML = '<div class="alert warn">No se encontraron datos. Ajuste los filtros.</div>'; return; }
    out.innerHTML = renderReporte(r);
  });
}
function descargarExport(formato) {
  window.location.href = `/api/reportes/${repTipo}/export?formato=${formato}&${qs()}`;
}
function renderReporte(r) {
  const head = `<div class="no-print row" style="margin:8px 0">
    <button class="btn sec" onclick="descargarExport('xlsx')">Exportar Excel (.xlsx)</button>
    <button class="btn sec" onclick="descargarExport('pdf')">Descargar PDF</button>
    <button class="btn sec" onclick="window.print()">Imprimir</button></div>
    <p class="muted">Período: ${esc(r.desde)} al ${esc(r.hasta)}</p>`;
  if (repTipo === 'ventas') {
    const i = r.indicadores;
    const cols = [['fecha', 'Fecha'], ['sede', 'Sede'], ['comprobante', 'Comprobante'], ['tipo_venta', 'Canal'], ['metodo_pago', 'Pago'], ['producto', 'Producto'], ['cantidad', 'Cant.'], ['subtotal', 'Subtotal']];
    return head + `<div class="grid3"><div class="kpi">Total ventas<b>${money(i.totalVentas)}</b></div><div class="kpi">Transacciones<b>${i.numeroTransacciones}</b></div>
      <div class="kpi">Ticket promedio<b>${money(i.ticketPromedio)}</b></div></div>
      <div class="grid2"><div class="card"><h3>Ventas por día</h3>${barras(r.porDia)}</div><div class="card"><h3>Top productos</h3>${barras(r.porProducto)}</div></div>
      ${tabla(cols, r.filas, ['subtotal'])}`;
  }
  if (repTipo === 'rentabilidad') {
    const t = r.totales;
    const cols = [['producto', 'Producto'], ['sede', 'Sede'], ['unidades', 'Unidades'], ['ingresos', 'Ingresos'], ['costos', 'Costos'], ['ganancia', 'Ganancia'], ['margen', 'Margen %']];
    return head + `<div class="grid3"><div class="kpi">Ingresos<b>${money(t.ingresos)}</b></div><div class="kpi">Costos<b>${money(t.costos)}</b></div>
      <div class="kpi">Ganancia bruta<b>${money(t.ganancia)}</b><small>Margen ${num(t.margen, 2)}%</small></div></div>
      <p class="muted">Se resaltan los productos/sedes con margen menor a ${num(r.margenMinimo, 0)}%.</p>
      ${tabla(cols, r.filas, ['ingresos', 'costos', 'ganancia'], f => f.bajoMargen)}`;
  }
  if (repTipo === 'inventario') {
    const cols = [['sede', 'Sede'], ['insumo', 'Insumo'], ['unidad', 'Unidad'], ['stock_actual', 'Stock actual'], ['stock_critico', 'Stock mínimo'], ['ingresos', 'Ingresos del período'], ['salidas', 'Salidas del período']];
    return head + tabla(cols, r.filas, [], f => f.en_alerta);
  }
  const cols = [['fecha', 'Fecha'], ['sede', 'Sede'], ['insumo', 'Insumo'], ['cantidad', 'Cantidad'], ['motivo', 'Motivo'], ['comentario', 'Comentario'], ['costo_total', 'Costo'], ['usuario', 'Registró']];
  return head + `<div class="grid3"><div class="kpi">Costo total de mermas<b>${money(r.costoTotal)}</b></div>
    ${Object.entries(r.costoPorMotivo).map(([k, v]) => `<div class="kpi">${esc(k)}<b>${money(v)}</b></div>`).join('')}</div>
    ${tabla(cols, r.filas, ['costo_total'])}`;
}
function tabla(cols, rows, dinero, resaltar) {
  return `<div class="card tbl-wrap"><table><tr>${cols.map(c => `<th>${c[1]}</th>`).join('')}</tr>
    ${rows.map(f => `<tr class="${resaltar && resaltar(f) ? 'alerta' : ''}">${cols.map(c => {
      const v = f[c[0]]; return `<td>${dinero.includes(c[0]) ? money(v) : (typeof v === 'number' || /^-?\d+\.\d+$/.test(v ?? '') ? num(v, 3) : esc(v))}</td>`; }).join('')}</tr>`).join('')}</table></div>`;
}
function barras(rows) {
  const max = Math.max(...rows.map(r => Number(r.total)), 1);
  return `<div class="bars">${rows.map(r => `<div class="bar"><span class="l">${esc(r.etiqueta)}</span><i style="width:${Math.round(Number(r.total) / max * 60)}%"></i><span>${money(r.total)}</span></div>`).join('')}</div>`;
}

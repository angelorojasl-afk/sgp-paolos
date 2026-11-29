/* ===== CUS-10 Usuarios · CUS-08 Recetas · Insumos · Auditoría ===== */
let _sedes = [], _roles = [];
async function viewUsuarios() {
  const [us, sedes, roles] = await Promise.all([get('/api/usuarios'), get('/api/catalogos/sedes'), get('/api/catalogos/roles')]);
  _sedes = sedes; _roles = roles; state.usuarios = us;
  $('#main').innerHTML = `<div class="card"><div class="row"><h2>Cuentas de usuario</h2><button class="btn" onclick="formUsuario()">+ Nuevo usuario</button></div>
    <div class="tbl-wrap"><table><tr><th>Usuario</th><th>Nombres</th><th>Rol</th><th>Sede</th><th>Estado</th><th></th></tr>
    ${us.map(u => `<tr><td><b>${esc(u.username)}</b></td><td>${esc(u.nombres_completos)}<br><small class="muted">${esc(u.correo || '')}</small></td><td>${esc(u.rol_nombre)}</td><td>${esc(u.sede || '—')}</td>
      <td>${u.activo ? '<span class="tag ok">Activo</span>' : '<span class="tag err">Inactivo</span>'}${u.requiere_cambio_clave ? ' <span class="tag warn">Cambio pendiente</span>' : ''}</td>
      <td><button class="btn small sec" onclick="formUsuario(${u.id_usuario})">Editar</button>
      <button class="btn small sec" onclick="formReset(${u.id_usuario})">Restablecer clave</button>
      ${u.activo ? `<button class="btn small sec" onclick="deshabilitar(${u.id_usuario})">Deshabilitar</button>` : `<button class="btn small sec" onclick="habilitar(${u.id_usuario})">Habilitar</button>`}</td></tr>`).join('')}
    </table></div></div>`;
}
function formUsuario(id) {
  const u = id ? state.usuarios.find(x => x.id_usuario === id) : {};
  modal(`<h2>${id ? 'Editar usuario' : 'Nuevo usuario'}</h2>
    ${id ? `<p>Usuario: <b>${esc(u.username)}</b></p>` : `<label>Nombre de usuario <input id="u-user" maxlength="40"></label>
      <label>Contraseña <input id="u-pass" type="password" autocomplete="new-password"></label>
      <p class="muted">Mínimo 8 caracteres con mayúscula, minúscula, número y símbolo.</p>`}
    <label>Nombres completos <input id="u-nom" value="${esc(u.nombres_completos || '')}"></label>
    <label>Correo electrónico <input id="u-mail" type="email" value="${esc(u.correo || '')}"></label>
    <div class="grid2"><label>Rol <select id="u-rol" onchange="rolCambia()">${opts(_roles, 'nombre_rol', 'descripcion', u.rol)}</select></label>
    <label id="u-sede-l">Sede <select id="u-sede">${opts(_sedes, 'id_sede', 'nombre', u.id_sede)}</select></label></div>
    <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Cancelar</button>
    <button class="btn" onclick="guardarUsuario(${id || 0})">Guardar</button></div>`);
  rolCambia();
}
function rolCambia() { $('#u-sede-l').hidden = !['CAJERO', 'COCINA', 'ALMACEN', 'SUPERVISOR'].includes($('#u-rol').value); }
async function guardarUsuario(id) {
  const body = {nombresCompletos: $('#u-nom').value, correo: $('#u-mail').value, rol: $('#u-rol').value, idSede: Number($('#u-sede').value)};
  await run(async () => {
    if (id) await api('PUT', '/api/usuarios/' + id, body);
    else await post('/api/usuarios', {...body, username: $('#u-user').value, password: $('#u-pass').value});
    closeModal(); toast('Usuario guardado', 'ok'); viewUsuarios();
  });
}
function formReset(id) {
  const u = state.usuarios.find(x => x.id_usuario === id);
  modal(`<h2>Restablecer contraseña</h2><p>Usuario: <b>${esc(u.username)}</b>. Deberá cambiarla en su próximo inicio de sesión.</p>
    <label>Nueva contraseña <input id="r-n" type="password" autocomplete="new-password"></label>
    <label>Confirmar contraseña <input id="r-c" type="password" autocomplete="new-password"></label>
    <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Cancelar</button><button class="btn" onclick="resetClave(${id})">Restablecer</button></div>`);
}
async function resetClave(id) {
  await run(async () => { const r = await post('/api/usuarios/' + id + '/reset-password', {nueva: $('#r-n').value, confirmacion: $('#r-c').value});
    closeModal(); toast(r.mensaje, 'ok'); viewUsuarios(); });
}
async function deshabilitar(id) {
  if (!confirm('¿Está seguro de deshabilitar este usuario?')) return;
  await run(async () => { await post('/api/usuarios/' + id + '/deshabilitar'); toast('Usuario deshabilitado', 'ok'); viewUsuarios(); });
}
async function habilitar(id) { await run(async () => { await post('/api/usuarios/' + id + '/habilitar'); viewUsuarios(); }); }

async function viewInsumos() {
  const ins = await get('/api/insumos?todos=true'); state.insumosAdmin = ins;
  $('#main').innerHTML = `<div class="card"><div class="row"><h2>Catálogo de insumos</h2><button class="btn" onclick="formInsumo()">+ Nuevo insumo</button></div>
    <div class="tbl-wrap"><table><tr><th>Código</th><th>Insumo</th><th>Unidad</th><th class="r">Costo unit.</th><th class="r">Stock crítico</th><th class="r">Stock óptimo</th><th>Estado</th><th></th></tr>
    ${ins.map(i => `<tr><td>${esc(i.codigo)}</td><td>${esc(i.nombre)}</td><td>${esc(i.unidad_medida)}</td><td class="r">${money(i.costo_unitario)}</td><td class="r">${num(i.stock_minimo_default)}</td><td class="r">${num(i.stock_optimo_default)}</td>
      <td>${i.activo ? '<span class="tag ok">Activo</span>' : '<span class="tag err">Inactivo</span>'}</td>
      <td><button class="btn small sec" onclick="formInsumo(${i.id_insumo})">Editar</button></td></tr>`).join('')}</table></div></div>`;
}
function formInsumo(id) {
  const i = id ? state.insumosAdmin.find(x => x.id_insumo === id) : {activo: true};
  modal(`<h2>${id ? 'Editar insumo' : 'Nuevo insumo'}</h2>
    <div class="grid2"><label>Código <input id="i-cod" value="${esc(i.codigo || '')}" placeholder="INS-010"></label>
    <label>Nombre <input id="i-nom" value="${esc(i.nombre || '')}"></label></div>
    <div class="grid2"><label>Unidad (kg, und, l…) <input id="i-uni" value="${esc(i.unidad_medida || '')}"></label>
    <label>Costo unitario (S/) <input id="i-cos" type="number" min="0" step="0.01" value="${i.costo_unitario ?? ''}"></label>
    <label>Stock crítico (&gt; 0) <input id="i-cri" type="number" min="0" step="0.001" value="${i.stock_minimo_default ?? ''}"></label>
    <label>Stock óptimo <input id="i-opt" type="number" min="0" step="0.001" value="${i.stock_optimo_default ?? ''}"></label></div>
    ${id ? `<label><input type="checkbox" id="i-act" style="width:auto" ${i.activo ? 'checked' : ''}> Activo</label>` : ''}
    <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Cancelar</button><button class="btn" onclick="guardarInsumo(${id || 0})">Guardar</button></div>`);
}
async function guardarInsumo(id) {
  const b = {codigo: $('#i-cod').value, nombre: $('#i-nom').value, unidadMedida: $('#i-uni').value, costoUnitario: Number($('#i-cos').value),
    stockMinimoDefault: Number($('#i-cri').value), stockOptimoDefault: Number($('#i-opt').value), activo: id ? $('#i-act').checked : true};
  await run(async () => { if (id) await api('PUT', '/api/insumos/' + id, b); else await post('/api/insumos', b);
    closeModal(); toast('Insumo guardado', 'ok'); viewInsumos(); });
}

let recItems = [], recInsumos = [], recCats = [];
async function viewRecetas() {
  const rs = await get('/api/recetas'); state.recetas = rs;
  $('#main').innerHTML = `<div class="card"><div class="row"><h2>Recetas estándar</h2><button class="btn" onclick="formReceta()">+ Nueva receta</button></div>
    <div class="tbl-wrap"><table><tr><th>Código</th><th>Producto</th><th>Categoría</th><th class="r">Ver.</th><th class="r">Precio</th><th class="r">Costo prod.</th><th class="r">Insumos</th><th>Estado</th><th></th></tr>
    ${rs.map(r => `<tr><td>${esc(r.codigo)}</td><td>${esc(r.nombre)}</td><td>${esc(r.categoria)}</td><td class="r">v${r.version}</td><td class="r">${money(r.precio_venta)}</td><td class="r">${money(r.costo_total_produccion)}</td><td class="r">${r.num_insumos}</td>
      <td>${r.activa ? '<span class="tag ok">Activa</span>' : '<span class="tag err">Inactiva</span>'}</td>
      <td><button class="btn small sec" onclick="formReceta(${r.id_receta})">Editar</button>
      ${r.activa ? '' : `<button class="btn small sec" onclick="activarReceta(${r.id_receta})">Activar</button>`}
      <button class="btn small sec" onclick="eliminarReceta(${r.id_receta})">Eliminar</button></td></tr>`).join('')}</table></div></div>`;
}
async function formReceta(id) {
  [recInsumos, recCats] = await Promise.all([get('/api/insumos'), get('/api/catalogos/categorias')]);
  let r = {codigo: '', nombre: '', id_categoria: recCats[0]?.id_categoria, precio_venta: '', items: []};
  if (id) r = await get('/api/recetas/' + id);
  recItems = r.items.map(i => ({idInsumo: i.id_insumo, cantidad: Number(i.cantidad_requerida)}));
  modal(`<h2>${id ? 'Editar receta' : 'Nueva receta'}</h2>
    <div class="grid2"><label>Código producto <input id="rc-cod" value="${esc(r.codigo || '')}" placeholder="PROD-010"></label>
    <label>Nombre del producto <input id="rc-nom" value="${esc(r.nombre)}"></label></div>
    <div class="grid2"><label>Categoría <select id="rc-cat">${opts(recCats, 'id_categoria', 'nombre', r.id_categoria)}</select></label>
    <label>Precio de venta (S/) <input id="rc-pre" type="number" min="0" step="0.10" value="${r.precio_venta}"></label></div>
    <h3>Insumos por unidad</h3>
    <div class="row"><label>Insumo <select id="rc-ins">${opts(recInsumos, 'id_insumo', x => `${x.nombre} (${x.unidad_medida})`)}</select></label>
    <label>Cantidad <input id="rc-cant" type="number" min="0" step="0.001"></label><button class="btn" onclick="addRecItem()">Agregar</button></div>
    <div id="rc-items"></div>
    ${id ? '<label><input type="checkbox" id="rc-aj" style="width:auto"> Ajustar también el inventario actual (si no, el cambio aplica solo a futuras ventas)</label>' : ''}
    <div class="modal-actions"><button class="btn sec" onclick="closeModal()">Cancelar</button><button class="btn" onclick="guardarReceta(${id || 0})">Guardar receta</button></div>`, true);
  pintarRecItems();
}
function addRecItem() {
  const id = Number($('#rc-ins').value), c = Number($('#rc-cant').value);
  if (!(c > 0)) return toast('Ingrese una cantidad mayor a cero', 'err');
  const l = recItems.find(x => x.idInsumo === id);
  if (l) l.cantidad = c; else recItems.push({idInsumo: id, cantidad: c});
  $('#rc-cant').value = ''; pintarRecItems();
}
function pintarRecItems() {
  let costo = 0;
  const filas = recItems.map((l, i) => {
    const n = recInsumos.find(x => x.id_insumo === l.idInsumo) || {nombre: '?', unidad_medida: '', costo_unitario: 0};
    const sub = l.cantidad * Number(n.costo_unitario); costo += sub;
    return `<tr><td>${esc(n.nombre)}</td><td class="r">${num(l.cantidad, 4)} ${esc(n.unidad_medida)}</td><td class="r">${money(sub)}</td><td><button class="btn small sec" onclick="quitarRecItem(${i})">Quitar</button></td></tr>`;
  }).join('');
  $('#rc-items').innerHTML = recItems.length ? `<table><tr><th>Insumo</th><th class="r">Cantidad</th><th class="r">Costo</th><th></th></tr>${filas}
    <tr><th colspan="2">Costo de producción estimado</th><th class="r">${money(costo)}</th><th></th></tr></table>` : '<p class="muted">Aún no hay insumos.</p>';
}
function quitarRecItem(i) { recItems.splice(i, 1); pintarRecItems(); }
async function guardarReceta(id) {
  const b = {codigo: $('#rc-cod').value, nombre: $('#rc-nom').value, idCategoria: Number($('#rc-cat').value), precioVenta: Number($('#rc-pre').value),
    items: recItems, ajustarInventario: id ? $('#rc-aj').checked : false};
  await run(async () => {
    if (id) await api('PUT', '/api/recetas/' + id, b); else await post('/api/recetas', b);
    closeModal(); toast('Receta guardada correctamente', 'ok'); viewRecetas();
  });
}
async function eliminarReceta(id) {
  if (!confirm('¿Está seguro de eliminar esta receta estándar?')) return;
  try { await api('DELETE', '/api/recetas/' + id); toast('Receta eliminada', 'ok'); viewRecetas(); }
  catch (e) {
    if (e.data && e.data.requiereDesactivacion) {
      if (confirm(e.message)) await run(async () => { const r = await post('/api/recetas/' + id + '/desactivar'); toast(r.mensaje, 'ok'); viewRecetas(); });
    } else toast(e.message, 'err');
  }
}
async function activarReceta(id) { await run(async () => { await post('/api/recetas/' + id + '/activar'); viewRecetas(); }); }

async function viewAuditoria() {
  const rows = await get('/api/auditoria');
  $('#main').innerHTML = `<div class="card"><h2>Registro de auditoría (inmutable)</h2>
    <div class="tbl-wrap"><table><tr><th>Fecha</th><th>Usuario</th><th>Sede</th><th>Módulo</th><th>Acción</th><th>Entidad</th><th>Detalle</th></tr>
    ${rows.map(r => `<tr><td>${fdate(r.fecha_hora)}</td><td>${esc(r.username || '—')}</td><td>${esc(r.sede || '—')}</td>
      <td>${esc(r.modulo)}</td><td><b>${esc(r.accion)}</b></td><td>${esc(r.entidad_afectada)} ${r.id_registro ? '#' + esc(r.id_registro) : ''}</td>
      <td><small>${esc(r.detalle || '')}</small></td></tr>`).join('')}</table></div></div>`;
}

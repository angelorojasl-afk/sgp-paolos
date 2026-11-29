/* ===== Utilidades generales, API y estructura SGP v1 ===== */
const $ = (s, r = document) => r.querySelector(s);
const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const money = n => 'S/ ' + Number(n || 0).toFixed(2);
const num = (n, d = 3) => Number(n || 0).toLocaleString('es-PE', {maximumFractionDigits: d});
const fdate = s => s ? new Date(s).toLocaleString('es-PE', {dateStyle: 'short', timeStyle: 'short'}) : '';
const state = {user: null, tab: null};

let pending = 0, busyTimer = null;
function busy(on) {
  pending += on ? 1 : -1;
  clearTimeout(busyTimer);
  if (pending > 0) busyTimer = setTimeout(() => $('#busy').hidden = false, 1500);
  else $('#busy').hidden = true;
}
async function api(method, url, body) {
  const opt = {method, credentials: 'same-origin', headers: {}};
  if (body !== undefined) { opt.headers['Content-Type'] = 'application/json'; opt.body = JSON.stringify(body); }
  busy(true);
  let res, txt;
  try { res = await fetch(url, opt); txt = await res.text(); }
  catch (e) { throw new Error('Sin conexión con el servidor'); }
  finally { busy(false); }
  let data = null;
  try { data = txt ? JSON.parse(txt) : null; } catch (e) { data = {}; }
  if (!res.ok) {
    if (res.status === 401 && state.user) { state.user = null; showLogin('Su sesión expiró. Inicie sesión nuevamente'); }
    if (res.status === 403 && data && data.cambiarPassword) showCambioPassword(true);
    const err = new Error((data && data.error) || ('Error ' + res.status));
    err.status = res.status; err.data = data || {};
    throw err;
  }
  return data;
}
const get = u => api('GET', u);
const post = (u, b) => api('POST', u, b === undefined ? {} : b);

function toast(msg, tipo = '') {
  const t = document.createElement('div');
  t.className = 'toast ' + tipo; t.textContent = msg;
  $('#toast-root').appendChild(t);
  setTimeout(() => t.remove(), 4500);
}
function modal(html, wide = false) {
  $('#modal-root').innerHTML = `<div class="modal-bg"><div class="modal ${wide ? 'wide' : ''}">${html}</div></div>`;
  document.body.classList.add('modal-open');
}
function closeModal() { $('#modal-root').innerHTML = ''; document.body.classList.remove('modal-open'); }
async function run(fn) { try { return await fn(); } catch (e) { toast(e.message, 'err'); } }
function opts(rows, val, txt, sel) {
  return rows.map(r => `<option value="${esc(r[val])}" ${String(r[val]) === String(sel) ? 'selected' : ''}>${esc(typeof txt === 'function' ? txt(r) : r[txt])}</option>`).join('');
}

const ROL = {
  ADMIN: 'Administrador del Sistema', GERENTE: 'Gerente General', CAJERO: 'Cajero',
  COCINA: 'Personal de Cocina', ALMACEN: 'Encargado de Almacén',
  SUPERVISOR: 'Supervisor de Sede', CONTABLE: 'Área Contable'
};
const TABS = [
  {id: 'pos', label: '🛒 Nueva venta', roles: ['CAJERO'], view: () => viewPos()},
  {id: 'caja', label: '💰 Caja y cuadre', roles: ['CAJERO'], view: () => viewCaja()},
  {id: 'stock', label: '📦 Inventario', roles: ['COCINA', 'ALMACEN', 'SUPERVISOR'], view: () => viewStock()},
  {id: 'alertas', label: '🚨 Alertas', roles: ['COCINA', 'ALMACEN', 'SUPERVISOR'], view: () => viewAlertas(), badge: true},
  {id: 'merma', label: '🗑️ Merma', roles: ['COCINA', 'ALMACEN'], view: () => viewMerma()},
  {id: 'pedidos', label: '🚚 Abastecimiento', roles: ['COCINA', 'ALMACEN', 'SUPERVISOR'], view: () => viewPedidos()},
  {id: 'mov', label: '↔️ Ingresos/Salidas', roles: ['ALMACEN'], view: () => viewMovimientos()},
  {id: 'recetas', label: '📋 Recetas', roles: ['ADMIN'], view: () => viewRecetas()},
  {id: 'insumos', label: '🧂 Insumos', roles: ['ADMIN'], view: () => viewInsumos()},
  {id: 'usuarios', label: '👤 Usuarios', roles: ['ADMIN'], view: () => viewUsuarios()},
  {id: 'reportes', label: '📊 Reportes', roles: ['GERENTE', 'ALMACEN', 'SUPERVISOR', 'CONTABLE'], view: () => viewReportes()},
  {id: 'auditoria', label: '🛡️ Auditoría', roles: ['ADMIN', 'GERENTE', 'CONTABLE'], view: () => viewAuditoria()},
];

function showLogin(msg) {
  stopPoll(); closeModal();
  $('#app').hidden = true; $('#login').hidden = false;
  const m = $('#login-msg'); m.hidden = !msg; m.textContent = msg || '';
  $('#l-pass').value = '';
}
async function init() {
  try { state.user = await get('/api/auth/me'); entrar(); }
  catch (e) { state.user = null; showLogin(); }
}
async function doLogin(ev) {
  ev.preventDefault();
  try {
    state.user = await post('/api/auth/login', {username: $('#l-user').value, password: $('#l-pass').value});
    if (state.user.requiereCambioClave) { $('#login').hidden = true; showCambioPassword(true); } else entrar();
  } catch (e) { showLogin(e.message); }
  return false;
}
function entrar() {
  closeModal();
  $('#login').hidden = true; $('#app').hidden = false;
  const u = state.user;
  $('#who').textContent = `${u.nombresCompletos} · ${ROL[u.rol] || u.rol}${u.sedeNombre ? ' · ' + u.sedeNombre : ''}`;
  const tabs = TABS.filter(t => t.roles.includes(u.rol));
  $('#nav').innerHTML = tabs.map(t => `<button id="t-${t.id}" onclick="go('${t.id}')">${t.label}${t.badge ? '<span class="badge" id="b-' + t.id + '" hidden>0</span>' : ''}</button>`).join('');
  $('#bell').hidden = !['COCINA', 'ALMACEN', 'SUPERVISOR'].includes(u.rol);
  go(tabs[0].id);
  startPoll();
}
function go(id) {
  state.tab = id;
  document.querySelectorAll('#nav button').forEach(b => b.classList.toggle('act', b.id === 't-' + id));
  const t = TABS.find(x => x.id === id);
  $('#main').innerHTML = '<p class="muted">Cargando…</p>';
  run(() => t.view());
}
async function logout() { try { await post('/api/auth/logout'); } catch (e) {} state.user = null; showLogin(); }
async function probarConexion() {
  try {
    const r = await fetch('/api/health/db'); await r.json();
    toast(r.ok ? 'Conexión a la base de datos Neon: OK' : 'No se pudo conectar a la base de datos', r.ok ? 'ok' : 'err');
  } catch (e) { toast('Sin conexión con el servidor', 'err'); }
}

function cambiarMiPassword() { showCambioPassword(false); }
function showCambioPassword(obligatorio) {
  modal(`<h2>${obligatorio ? 'Debe cambiar su contraseña' : 'Cambiar mi contraseña'}</h2>
    ${obligatorio ? '<p class="alert warn">Su contraseña fue restablecida por el administrador. Defina una nueva para continuar.</p>' : ''}
    <label>Contraseña actual <input id="cp-a" type="password" autocomplete="current-password"></label>
    <label>Nueva contraseña <input id="cp-n" type="password" autocomplete="new-password"></label>
    <p class="muted">Mínimo 8 caracteres con mayúscula, minúscula, número y símbolo.</p>
    <div class="modal-actions">
      ${obligatorio ? '<button class="btn sec" onclick="logout()">Salir</button>' : '<button class="btn sec" onclick="closeModal()">Cancelar</button>'}
      <button class="btn" onclick="guardarPassword()">Guardar</button></div>`);
}
async function guardarPassword() {
  await run(async () => {
    state.user = await post('/api/auth/cambiar-password', {actual: $('#cp-a').value, nueva: $('#cp-n').value});
    toast('Contraseña actualizada', 'ok'); entrar();
  });
}

let pollTimer = null;
function startPoll() {
  stopPoll();
  if (!['COCINA', 'ALMACEN', 'SUPERVISOR'].includes(state.user.rol)) return;
  poll(); pollTimer = setInterval(poll, 15000);
}
function stopPoll() { clearInterval(pollTimer); pollTimer = null; }
async function poll() {
  try {
    const [al, no] = await Promise.all([get('/api/alertas'), get('/api/notificaciones')]);
    const b = $('#b-alertas'); if (b) { b.textContent = al.length; b.hidden = al.length === 0; }
    state.notifs = no;
    $('#bell-n').textContent = no.length;
    if (!$('#bell-box').hidden) pintarBell();
    if (state.tab === 'alertas' && !$('#modal-root').innerHTML) { state.alertas = al; pintarAlertas(); }
  } catch (e) {}
}
function toggleBell() { const b = $('#bell-box'); b.hidden = !b.hidden; if (!b.hidden) pintarBell(); }
function pintarBell() {
  const n = state.notifs || [];
  $('#bell-box').innerHTML = n.length ? n.map(x => `<div class="it"><span>${esc(x.mensaje)}<br><small class="muted">${fdate(x.fecha_creacion)}</small></span>
      <button class="btn small sec" onclick="leerNotif(${x.id_notificacion})">✓</button></div>`).join('') : '<p class="muted">Sin notificaciones nuevas</p>';
}
async function leerNotif(id) { await run(async () => { await post('/api/notificaciones/' + id + '/leer'); await poll(); }); }

// Aplicación de mantenimiento y operaciones: llama desde el navegador a las APIs REST de los microservicios.

// ── 1. Configuración ────────────────────────────────────────────────────────
const API = {
  identity: 'http://localhost:8081/api/v1/auth',
  zones: 'http://localhost:8083/api/v1/zones',
  inventory: 'http://localhost:8084/api/v1/inventory/vehicles',
  availability: 'http://localhost:8085/api/v1/availability/vehicles',
  telemetry: 'http://localhost:8086/api/v1/telemetry',
  maintenance: 'http://localhost:8089/api/v1/maintenance/orders',
  relocation: 'http://localhost:8091/api/v1/relocation/orders'
};

const BATERIA_BAJA = 20;   // mismo umbral que el servicio telemetry
const TIPOS = { BIKE: 'Bicicleta', SCOOTER: 'Patinete', UNKNOWN: 'Desconocido' };
const TAREAS = { RECHARGE: 'Recarga', REPAIR: 'Reparación', REVIEW: 'Revisión' };
const ESTADOS_RECURSO = {
  AVAILABLE: 'Disponible', RESERVED: 'Reservado', IN_USE: 'En uso', LOW_BATTERY: 'Batería baja',
  WITHDRAWN: 'Retirado de la calle', CHARGING: 'En recarga', REPAIRING: 'En reparación',
  READY_FOR_SERVICE: 'Listo para volver', RETIRED: 'Dado de baja'
};
const ESTADOS_ORDEN = {
  OPEN: 'Abierta', WITHDRAWN: 'Recurso retirado', IN_PROGRESS: 'En curso', READY_FOR_SERVICE: 'Lista para volver',
  CREATED: 'Creada', ASSIGNED: 'Asignada', COMPLETED: 'Completada', CANCELLED: 'Cancelada'
};
const MOTIVOS = {   // códigos que escriben el sistema y las incidencias; los del personal son texto libre
  LOW_BATTERY: 'Batería baja', FAULT_DETECTED: 'Avería detectada', MAINTENANCE_DUE: 'Demasiados usos sin revisión',
  INCIDENT_FAULT: 'Incidencia: avería', INCIDENT_VANDALISM: 'Incidencia: vandalismo',
  INCIDENT_BLOCKED: 'Incidencia: bloqueado'
};

// La sesión se guarda en la pestaña: sobrevive a recargar la página, no a cerrarla.
let sesion = JSON.parse(sessionStorage.getItem('sesion-mantenimiento'));
let nombresZona = {};   // { 'ZONE-1': 'Triana', ... }
let flota = [];         // recursos con su estado y zona actuales (availability)
let ordenes = [];       // órdenes de mantenimiento

const $ = id => document.getElementById(id);

// ── 2. Llamadas HTTP ────────────────────────────────────────────────────────
async function llamar(url, metodo = 'GET', cuerpo) {
  const cabeceras = { 'Content-Type': 'application/json' };
  if (sesion) cabeceras['Authorization'] = `Bearer ${sesion.accessToken}`;
  let respuesta;
  try {
    respuesta = await fetch(url, { method: metodo, headers: cabeceras, body: cuerpo && JSON.stringify(cuerpo) });
  } catch {
    throw new Error('No se puede conectar con el servicio. ¿Está levantado Docker Compose?');
  }
  const datos = await respuesta.json().catch(() => null);
  if (!respuesta.ok) {
    // Los servicios devuelven el motivo del error en el campo "detail" (formato ProblemDetail)
    throw new Error(datos?.detail || datos?.message || `Error HTTP ${respuesta.status}`);
  }
  return datos;
}

// ── 3. Utilidades de pantalla ───────────────────────────────────────────────
function mostrarMensaje(texto, esError = false) {
  $('mensaje').textContent = texto;
  $('mensaje').className = esError ? 'error' : '';
  $('mensaje').hidden = !texto;
}

const nombreZona = id => nombresZona[id] || id || '-';
const nombreTipo = tipo => TIPOS[tipo] || tipo || '-';
const codigo = id => id.slice(0, 8);
const fecha = iso => iso ? new Date(iso).toLocaleString('es-ES', { dateStyle: 'short', timeStyle: 'short' }) : '-';
const esperar = ms => new Promise(resolve => setTimeout(resolve, ms));
const estaAbierta = orden => orden.status !== 'COMPLETED' && orden.status !== 'CANCELLED';
const ordenAbiertaDe = vehicleId => ordenes.find(o => o.vehicleId === vehicleId && estaAbierta(o));

function boton(texto, accion, clase = '') {
  const b = document.createElement('button');
  b.textContent = texto;
  b.className = clase;
  b.addEventListener('click', accion);
  return b;
}

/** Dibuja una tabla. Cada celda es un texto o una lista de botones. */
function pintarTabla(id, columnas, filas, textoVacio) {
  if (filas.length === 0) {
    $(id).textContent = textoVacio;
    return;
  }
  const tabla = document.createElement('table');
  const cabecera = tabla.createTHead().insertRow();
  for (const columna of columnas) {
    const th = document.createElement('th');
    th.textContent = columna;
    cabecera.append(th);
  }
  const cuerpo = tabla.createTBody();
  for (const fila of filas) {
    const tr = cuerpo.insertRow();
    for (const celda of fila) {
      tr.insertCell().append(...(Array.isArray(celda) ? celda : [celda]));
    }
  }
  $(id).replaceChildren(tabla);
}

/** Datos de un formulario, sin los campos que se han dejado vacíos. */
function leerFormulario(formulario) {
  return Object.fromEntries([...new FormData(formulario)].filter(([, valor]) => valor !== ''));
}

/** Abre una ventana emergente. Devuelve su formulario al aceptar, o null si se cierra sin aceptar. */
function abrirDialogo(id) {
  const dialogo = $(id);
  const formulario = dialogo.querySelector('form');
  formulario.reset();
  dialogo.returnValue = '';
  dialogo.showModal();
  return new Promise(resolve => {
    dialogo.addEventListener('close', () => resolve(dialogo.returnValue === 'ok' ? formulario : null), { once: true });
  });
}

/** Ejecuta una acción con los botones bloqueados (evita el doble clic) y muestra el resultado. */
async function ejecutar(accion) {
  const botones = [...document.querySelectorAll('button')];
  botones.forEach(b => { b.disabled = true; });
  mostrarMensaje('');
  try {
    mostrarMensaje(await accion() || '');
  } catch (error) {
    mostrarMensaje(error.message, true);
  } finally {
    botones.forEach(b => { b.disabled = false; });
  }
}

/** Acción que cambia datos: availability se entera por un evento de RabbitMQ, así que se espera un poco. */
function enviar(url, cuerpo, mensaje) {
  return ejecutar(async () => {
    try {
      await llamar(url, 'POST', cuerpo);
      return mensaje;
    } finally {
      await esperar(1000);
      await cargarDatos();
    }
  });
}

// ── 4. Sesión ───────────────────────────────────────────────────────────────
async function iniciarSesion({ email, password }) {
  const token = await llamar(`${API.identity}/login`, 'POST', { email, password });
  if (token.role !== 'MAINTENANCE' && token.role !== 'ADMIN') {
    throw new Error('Esta aplicación es solo para el personal de mantenimiento');
  }
  sesion = { ...token, email };
  sessionStorage.setItem('sesion-mantenimiento', JSON.stringify(sesion));
  await abrirPantallaPrincipal();
}

function cerrarSesion() {
  sessionStorage.removeItem('sesion-mantenimiento');
  location.reload();
}

// ── 5. Carga de datos ───────────────────────────────────────────────────────
async function abrirPantallaPrincipal() {
  $('form-login').hidden = true;
  $('pantalla-principal').hidden = false;
  $('boton-salir').hidden = false;
  $('responsable').defaultValue = sesion.email;   // por defecto, las órdenes se asignan a quien ha entrado
  try {
    await cargarZonas();
  } finally {
    await cargarDatos();   // aunque falle el catálogo de zonas, se muestra el resto
  }
}

async function cargarZonas() {
  const zonas = await llamar(API.zones);
  nombresZona = Object.fromEntries(zonas.map(z => [z.id, z.name]));
  for (const lista of document.querySelectorAll('select.zonas')) {
    const esFiltro = lista.id === 'filtro-zona';
    const permitidas = zonas.filter(z => esFiltro || z.parkingAllowed);   // solo donde se pueden dejar recursos
    lista.replaceChildren(new Option(esFiltro ? 'Todas' : 'Elige una zona', ''),
      ...permitidas.map(z => new Option(z.name, z.id)));
  }
}

async function cargarDatos() {
  // Cada sección captura su propio error: si un microservicio está caído, las demás se siguen mostrando
  const [flotaCargada] = await Promise.all([
    cargarSeccion('flota', async () => { flota = await llamar(API.availability); }),
    cargarSeccion('ordenes', async () => { ordenes = await llamar(API.maintenance); pintarOrdenes(); }),
    cargarSeccion('recolocaciones', cargarRecolocaciones)
  ]);
  if (flotaCargada) pintarFlota();   // se pinta después porque también muestra las órdenes
  await cargarSeccion('alertas', cargarAlertas);   // al final, porque usa la flota y las órdenes
}

async function cargarSeccion(id, cargar) {
  try {
    await cargar();
    return true;
  } catch (error) {
    $(id).textContent = `No se ha podido cargar: ${error.message}`;
    return false;
  }
}

/** Celda de acciones de un recurso: crear una orden o, si ya tiene una abierta, en qué punto está. */
function accionesRecurso(vehicleId, tareaSugerida) {
  const orden = ordenAbiertaDe(vehicleId);
  return orden
    ? `Orden de ${TAREAS[orden.type].toLowerCase()}: ${ESTADOS_ORDEN[orden.status].toLowerCase()}`
    : [boton('Crear orden', () => crearOrden(vehicleId, tareaSugerida))];
}

async function cargarAlertas() {
  const alertas = await llamar(`${API.telemetry}/alerts`);
  const filas = [];
  for (const alerta of alertas) {
    // availability tiene la zona y el estado actuales; telemetry, la batería, las averías y los usos
    const recurso = flota.find(r => r.vehicleId === alerta.vehicleId) || alerta;
    if (recurso.state === 'RETIRED') continue;
    const problemas = [];
    if (alerta.hasFault) problemas.push('Avería');
    if (alerta.batteryLevel < BATERIA_BAJA) problemas.push('Batería baja');
    if (problemas.length === 0) problemas.push('Uso anómalo: demasiados usos sin revisión');
    const tarea = alerta.hasFault ? 'REPAIR' : alerta.batteryLevel < BATERIA_BAJA ? 'RECHARGE' : 'REVIEW';
    filas.push([codigo(alerta.vehicleId), nombreTipo(recurso.vehicleType), nombreZona(recurso.zoneId),
      `${alerta.batteryLevel} %`, String(alerta.usesSinceReview), problemas.join(' y '),
      accionesRecurso(alerta.vehicleId, tarea)]);
  }
  pintarTabla('alertas', ['Código', 'Tipo', 'Zona', 'Batería', 'Usos', 'Problema', 'Orden'], filas,
    'Ningún recurso tiene batería baja, avería ni uso anómalo.');
}

function pintarFlota() {
  const zona = $('filtro-zona').value;
  const estado = $('filtro-estado').value;
  const visibles = flota.filter(r => (!zona || r.zoneId === zona) && (!estado || r.state === estado));
  pintarTabla('flota', ['Código', 'Tipo', 'Zona', 'Estado', 'Orden'], visibles.map(r => [
    codigo(r.vehicleId), nombreTipo(r.vehicleType), nombreZona(r.zoneId), ESTADOS_RECURSO[r.state],
    r.state === 'RETIRED' ? '-' : accionesRecurso(r.vehicleId, 'REVIEW')
  ]), 'No hay recursos con estos filtros.');
}

function pintarOrdenes() {
  const verAbiertas = $('filtro-ordenes').value === 'abiertas';
  const visibles = ordenes.filter(o => estaAbierta(o) === verAbiertas);
  pintarTabla('ordenes', ['Creada', 'Tarea', 'Recurso', 'Zona', 'Motivo', 'Responsable', 'Estado', 'Acciones'],
    visibles.map(o => [
      fecha(o.createdAt), TAREAS[o.type], `${nombreTipo(o.vehicleType)} ${codigo(o.vehicleId)}`,
      nombreZona(o.zoneId), MOTIVOS[o.reason] || o.reason || '-', o.assignedTo || 'Sin asignar',
      ESTADOS_ORDEN[o.status], accionesOrden(o)
    ]), verAbiertas ? 'No hay órdenes abiertas.' : 'Todavía no hay órdenes cerradas.');
}

/** Solo se ofrece el siguiente paso del ciclo: OPEN → WITHDRAWN → IN_PROGRESS → READY_FOR_SERVICE → COMPLETED. */
function accionesOrden(o) {
  const url = `${API.maintenance}/${o.id}`;
  const asignar = boton('Asignar', () => asignarOrden(url), 'secundario');
  switch (o.status) {
    case 'OPEN': return [
      boton('Retirar de la calle', () => enviar(`${url}/withdraw`, null, 'Recurso retirado: ya no se puede reservar.')),
      asignar,
      boton('Cancelar', () => enviar(`${url}/cancel`, null, 'Orden cancelada.'), 'secundario')];
    case 'WITHDRAWN': return [
      boton(`Empezar ${TAREAS[o.type].toLowerCase()}`, () => enviar(`${url}/start`, null, 'Tarea empezada.')), asignar];
    case 'IN_PROGRESS': return [boton('Terminar tarea', () => terminarTarea(url)), asignar];
    case 'READY_FOR_SERVICE': return [boton('Poner en servicio', () => ponerEnServicio(url, o.zoneId))];
    default: return o.notes || '-';
  }
}

async function cargarRecolocaciones() {
  const lista = await llamar(API.relocation);
  pintarTabla('recolocaciones', ['Creada', 'Desde', 'Hasta', 'Recursos', 'Origen', 'Responsable', 'Estado', 'Acciones'],
    lista.map(o => [
      fecha(o.createdAt), nombreZona(o.sourceZoneId), nombreZona(o.targetZoneId),
      o.vehiclesMoved == null ? `${o.vehiclesToMove} por mover` : `${o.vehiclesMoved} de ${o.vehiclesToMove} movidos`,
      o.origin === 'SYSTEM' ? 'Sistema' : 'Personal', o.assignedTo || 'Sin asignar',
      ESTADOS_ORDEN[o.status], accionesRecolocacion(o)
    ]), 'No hay órdenes de recolocación.');
}

/** Ciclo de una recolocación: CREATED → ASSIGNED → IN_PROGRESS → COMPLETED. */
function accionesRecolocacion(o) {
  const url = `${API.relocation}/${o.id}`;
  const cancelar = boton('Cancelar', () => enviar(`${url}/cancel`, null, 'Orden cancelada.'), 'secundario');
  switch (o.status) {
    case 'CREATED': return [boton('Asignar', () => asignarOrden(url)), cancelar];
    case 'ASSIGNED': return [boton('Empezar', () => enviar(`${url}/start`, null, 'Recolocación en curso.')), cancelar];
    case 'IN_PROGRESS': return [boton('Completar', () => completarRecolocacion(url, o))];
    default: return '-';
  }
}

// ── 6. Acciones que piden datos en una ventana emergente ────────────────────
async function crearOrden(vehicleId, tareaSugerida) {
  const respuesta = abrirDialogo('dialogo-orden');
  $('dialogo-orden').querySelector('[name=type]').value = tareaSugerida;
  const formulario = await respuesta;
  if (formulario) {
    enviar(API.maintenance, { vehicleId, ...leerFormulario(formulario) }, 'Orden creada. El siguiente paso es retirar el recurso.');
  }
}

async function asignarOrden(url) {
  const formulario = await abrirDialogo('dialogo-asignar');
  if (formulario) enviar(`${url}/assign`, leerFormulario(formulario), 'Orden asignada.');
}

async function terminarTarea(url) {
  const formulario = await abrirDialogo('dialogo-terminar');
  if (formulario) enviar(`${url}/complete`, leerFormulario(formulario), 'Tarea terminada. El recurso está listo para volver.');
}

async function ponerEnServicio(url, zonaActual) {
  const respuesta = abrirDialogo('dialogo-servicio');
  $('dialogo-servicio').querySelector('[name=zoneId]').value = zonaActual;
  const formulario = await respuesta;
  if (formulario) enviar(`${url}/return-to-service`, leerFormulario(formulario), 'El recurso vuelve a estar disponible.');
}

async function completarRecolocacion(url, orden) {
  // Solo se pueden mover recursos que ahora mismo estén disponibles en la zona de origen
  const candidatos = flota.filter(r => r.zoneId === orden.sourceZoneId && r.state === 'AVAILABLE');
  $('texto-completar').textContent = candidatos.length
    ? `Marca los recursos movidos de ${nombreZona(orden.sourceZoneId)} a ${nombreZona(orden.targetZoneId)}. `
      + `La orden pide ${orden.vehiclesToMove}.`
    : 'No hay recursos disponibles en la zona de origen: la orden se cerrará sin mover ninguno.';
  $('recursos-movidos').replaceChildren(...candidatos.map(r => {
    const casilla = document.createElement('input');
    casilla.type = 'checkbox';
    casilla.name = 'vehicleIds';
    casilla.value = r.vehicleId;
    const etiqueta = document.createElement('label');
    etiqueta.append(casilla, `${nombreTipo(r.vehicleType)} ${codigo(r.vehicleId)}`);
    return etiqueta;
  }));
  const formulario = await abrirDialogo('dialogo-completar');
  if (!formulario) return;
  const vehicleIds = new FormData(formulario).getAll('vehicleIds');
  if (vehicleIds.length === 0 && candidatos.length > 0) {
    mostrarMensaje('Marca al menos un recurso movido para completar la orden.', true);
    return;
  }
  enviar(`${url}/complete`, { vehicleIds }, `Recolocación completada. Recursos movidos: ${vehicleIds.length}.`);
}

// ── 7. Eventos de la página ─────────────────────────────────────────────────
$('form-login').addEventListener('submit', e => {
  e.preventDefault();
  const datos = leerFormulario(e.target);
  ejecutar(() => iniciarSesion(datos));
});
$('form-compra').addEventListener('submit', e => {
  e.preventDefault();
  enviar(API.inventory, leerFormulario(e.target), 'Compra registrada. Los recursos nuevos ya están en la flota.');
});
$('form-recolocacion').addEventListener('submit', e => {
  e.preventDefault();
  enviar(API.relocation, { ...leerFormulario(e.target), reason: 'Creada por el personal' }, 'Orden de recolocación creada.');
});
$('filtro-estado').replaceChildren(new Option('Todos', ''),
  ...Object.entries(ESTADOS_RECURSO).map(([valor, texto]) => new Option(texto, valor)));
$('filtro-zona').addEventListener('change', pintarFlota);
$('filtro-estado').addEventListener('change', pintarFlota);
$('filtro-ordenes').addEventListener('change', pintarOrdenes);
$('boton-actualizar').addEventListener('click', () => ejecutar(cargarDatos));
$('boton-salir').addEventListener('click', cerrarSesion);

if (sesion) ejecutar(abrirPantallaPrincipal);
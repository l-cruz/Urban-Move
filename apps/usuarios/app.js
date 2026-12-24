// Aplicación de usuarios finales: llama desde el navegador a las APIs REST de los microservicios.
 
// ── 1. Configuración ────────────────────────────────────────────────────────
const API = {
  identity: 'http://localhost:8081/api/v1/auth',
  profiles: 'http://localhost:8082/api/v1/profiles',
  zones: 'http://localhost:8083/api/v1/zones',
  availability: 'http://localhost:8085/api/v1/availability',
  reservations: 'http://localhost:8087/api/v1/reservations',
  rides: 'http://localhost:8088/api/v1/rides'
};
 
const TIPOS = { BIKE: 'Bicicleta', SCOOTER: 'Patinete' };
const ESTADOS = {
  PENDING: 'Pendiente de confirmar', CONFIRMED: 'Confirmada', FULFILLED: 'Usada en un viaje',
  CANCELLED: 'Cancelada', EXPIRED: 'Caducada', IN_PROGRESS: 'En curso', FINISHED: 'Finalizado'
};
 
// La sesión (token, userId...) se guarda en la pestaña: sobrevive a recargar la página, no a cerrarla.
let sesion = JSON.parse(sessionStorage.getItem('sesion'));
let nombresZona = {};    // { 'ZONE-1': 'Triana', ... }
let viajeActivo = null;
 
const $ = id => document.getElementById(id);
 
// ── 2. Llamadas HTTP ────────────────────────────────────────────────────────
async function llamar(url, metodo = 'GET', cuerpo) {
  const cabeceras = { 'Content-Type': 'application/json' };
  if (sesion) {
    cabeceras['Authorization'] = `Bearer ${sesion.accessToken}`;
    cabeceras['X-User-Id'] = sesion.userId;   // lo exigen reservations y rides
  }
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
  if (texto) $('mensaje').scrollIntoView({ block: 'nearest' });
}
 
const nombreZona = id => nombresZona[id] || id || '-';
const fecha = iso => iso ? new Date(iso).toLocaleString('es-ES', { dateStyle: 'short', timeStyle: 'short' }) : '-';
const euros = n => n == null ? '-' : n.toLocaleString('es-ES', { style: 'currency', currency: 'EUR' });
const duracion = s => s == null ? '-' : `${Math.floor(s / 60)} min ${s % 60} s`;
const esperar = ms => new Promise(resolve => setTimeout(resolve, ms));
 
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
 
/** Ejecuta una acción del usuario con los botones bloqueados (evita el doble clic) y muestra el resultado. */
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
function cambiar(peticion) {
  return ejecutar(async () => {
    try {
      return await peticion();
    } finally {
      await esperar(1000);
      await cargarDatos();
    }
  });
}
 
// ── 4. Registro y sesión ────────────────────────────────────────────────────
async function iniciarSesion(email, password) {
  const token = await llamar(`${API.identity}/login`, 'POST', { email, password });
  if (token.role !== 'USER') {
    throw new Error('Esta aplicación es solo para usuarios finales');
  }
  sesion = token;
  sessionStorage.setItem('sesion', JSON.stringify(sesion));
  await abrirPantallaPrincipal();
}
 
async function registrar(datos) {
  await llamar(`${API.identity}/register`, 'POST', datos);
  await esperar(1000);   // el perfil lo crea user-profiles al recibir el evento UserRegistered
  await iniciarSesion(datos.email, datos.password);
  return 'Cuenta creada. ¡Te damos la bienvenida!';
}
 
function cerrarSesion() {
  sessionStorage.removeItem('sesion');
  location.reload();
}
 
// ── 5. Carga de datos ───────────────────────────────────────────────────────
async function abrirPantallaPrincipal() {
  $('pantalla-acceso').hidden = true;
  $('pantalla-principal').hidden = false;
  $('boton-salir').hidden = false;
  try {
    await cargarZonas();
  } finally {
    await cargarDatos();   // aunque falle el catálogo de zonas, se muestra el resto
  }
}
 
async function cargarZonas() {
  const zonas = await llamar(API.zones);
  nombresZona = Object.fromEntries(zonas.map(z => [z.id, z.name]));
  $('filtro-zona').replaceChildren(new Option('Todas', ''), ...zonas.map(z => new Option(z.name, z.id)));
  $('zona-destino').replaceChildren(new Option('Elige una zona', ''),
    ...zonas.map(z => new Option(z.parkingAllowed ? z.name : `${z.name} (no se puede aparcar)`, z.id)));
}
 
async function cargarDatos() {
  // Cada sección captura su propio error: si un microservicio está caído, las demás se siguen mostrando
  await Promise.all([
    cargarSeccion('perfil', cargarPerfil),
    cargarSeccion('vehiculos', cargarVehiculos),
    cargarSeccion('historial-reservas', cargarReservas),
    cargarSeccion('historial-viajes', cargarViajes)
  ]);
}
 
async function cargarSeccion(id, cargar) {
  try {
    await cargar();
  } catch (error) {
    $(id).textContent = `No se ha podido cargar: ${error.message}`;
  }
}
 
async function cargarPerfil() {
  const p = await llamar(`${API.profiles}/${sesion.userId}`);
  $('perfil').textContent = [p.fullName, p.email, p.phone].filter(Boolean).join(' · ');
}
 
async function cargarVehiculos() {
  const filtros = new URLSearchParams({ state: 'AVAILABLE' });
  if ($('filtro-zona').value) filtros.set('zoneId', $('filtro-zona').value);
  if ($('filtro-tipo').value) filtros.set('vehicleType', $('filtro-tipo').value);
  const vehiculos = await llamar(`${API.availability}/vehicles?${filtros}`);
  pintarTabla('vehiculos', ['Tipo', 'Zona', 'Código', ''], vehiculos.map(v => [
    TIPOS[v.vehicleType] || v.vehicleType,
    nombreZona(v.zoneId),
    v.vehicleId.slice(0, 8),
    [boton('Reservar', () => reservar(v.vehicleId)),
     boton('Empezar viaje', () => empezarViaje(v.vehicleId), 'secundario')]
  ]), 'No hay vehículos disponibles con estos filtros.');
}
 
async function cargarReservas() {
  const reservas = await llamar(`${API.reservations}/user/${sesion.userId}`);
  const activas = reservas.filter(r => r.status === 'PENDING' || r.status === 'CONFIRMED');
  $('seccion-reservas').hidden = activas.length === 0;
  pintarTabla('reservas-activas', ['Tipo', 'Zona', 'Código', 'Estado', ''], activas.map(r => [
    TIPOS[r.vehicleType] || r.vehicleType,
    nombreZona(r.zoneId),
    r.vehicleId.slice(0, 8),
    ESTADOS[r.status],
    [r.status === 'PENDING'
      ? boton('Confirmar', () => confirmarReserva(r.id))
      : boton('Empezar viaje', () => empezarViaje(r.vehicleId)),
     boton('Cancelar', () => cancelarReserva(r.id), 'secundario')]
  ]), '');
  pintarTabla('historial-reservas', ['Fecha', 'Tipo', 'Zona', 'Estado'], reservas.map(r => [
    fecha(r.createdAt), TIPOS[r.vehicleType] || r.vehicleType || '-', nombreZona(r.zoneId), ESTADOS[r.status]
  ]), 'Todavía no tienes reservas.');
}
 
async function cargarViajes() {
  const viajes = await llamar(`${API.rides}/user/${sesion.userId}`);
  viajeActivo = viajes.find(v => v.status === 'IN_PROGRESS') || null;
  $('seccion-viaje').hidden = !viajeActivo;
  if (viajeActivo) {
    $('datos-viaje').textContent = `${TIPOS[viajeActivo.vehicleType] || viajeActivo.vehicleType} desde `
      + `${nombreZona(viajeActivo.originZoneId)}, empezado el ${fecha(viajeActivo.startedAt)}`;
  }
  pintarTabla('historial-viajes', ['Inicio', 'Tipo', 'Origen', 'Destino', 'Duración', 'Coste', 'Estado'],
    viajes.map(v => [
      fecha(v.startedAt), TIPOS[v.vehicleType] || v.vehicleType, nombreZona(v.originZoneId),
      nombreZona(v.destinationZoneId), duracion(v.durationSeconds), euros(v.cost), ESTADOS[v.status]
    ]), 'Todavía no tienes viajes.');
}
 
// ── 6. Acciones del usuario ─────────────────────────────────────────────────
const reservar = vehicleId => cambiar(async () => {
  await llamar(API.reservations, 'POST', { userId: sesion.userId, vehicleId });
  return 'Reserva creada. Confírmala antes de que caduque.';
});
 
const confirmarReserva = id => cambiar(async () => {
  await llamar(`${API.reservations}/${id}/confirm`, 'PATCH');
  return 'Reserva confirmada. Ya puedes empezar el viaje.';
});
 
const cancelarReserva = id => cambiar(async () => {
  await llamar(`${API.reservations}/${id}/cancel`, 'PATCH');
  return 'Reserva cancelada.';
});
 
const empezarViaje = vehicleId => cambiar(async () => {
  await llamar(API.rides, 'POST', { userId: sesion.userId, vehicleId });
  return 'Viaje empezado. ¡Buen viaje!';
});
 
const finalizarViaje = destinationZoneId => cambiar(async () => {
  const viaje = await llamar(`${API.rides}/${viajeActivo.id}/finish`, 'POST', { destinationZoneId });
  return `Viaje finalizado en ${nombreZona(viaje.destinationZoneId)}. Coste: ${euros(viaje.cost)}.`;
});
 
// ── 7. Eventos de la página ─────────────────────────────────────────────────
$('form-login').addEventListener('submit', e => {
  e.preventDefault();
  const datos = Object.fromEntries(new FormData(e.target));
  ejecutar(() => iniciarSesion(datos.email, datos.password));
});
$('form-registro').addEventListener('submit', e => {
  e.preventDefault();
  const datos = Object.fromEntries(new FormData(e.target));
  ejecutar(() => registrar(datos));
});
$('form-finalizar').addEventListener('submit', e => {
  e.preventDefault();
  finalizarViaje($('zona-destino').value);
});
$('filtro-zona').addEventListener('change', () => ejecutar(cargarVehiculos));
$('filtro-tipo').addEventListener('change', () => ejecutar(cargarVehiculos));
$('boton-actualizar').addEventListener('click', () => ejecutar(cargarDatos));
$('boton-salir').addEventListener('click', cerrarSesion);
 
if (sesion) ejecutar(abrirPantallaPrincipal);
// Dashboard operativo: muestra los indicadores agregados que calcula el servicio analytics. Solo lee datos.
 
// ── 1. Configuración ────────────────────────────────────────────────────────
const API = {
  analytics: 'http://localhost:8093/api/v1/analytics',
  zones: 'http://localhost:8083/api/v1/zones'
};
 
const SEGUNDOS_ACTUALIZACION = 30;
const TIPOS = { BIKE: 'Bicicleta', SCOOTER: 'Patinete', UNKNOWN: 'Desconocido' };
const ESTADOS_RECURSO = {
  AVAILABLE: 'Disponibles', RESERVED: 'Reservados', IN_USE: 'En uso', CHARGING: 'En carga',
  REPAIRING: 'En reparación', WITHDRAWN: 'Retirados', LOW_BATTERY: 'Batería baja',
  READY_FOR_SERVICE: 'Listos para volver', RETIRED: 'Dados de baja'
};
const ESTADOS_ZONA = { DEFICIT: ['Déficit', 'mal'], SURPLUS: ['Exceso', 'aviso'], BALANCED: ['Equilibrada', 'bien'] };
const ESTADOS_SERVICIO = { UP: ['Activo', 'bien'], DOWN: ['Con fallos', 'mal'], UNREACHABLE: ['No responde', 'mal'] };
 
// Cada servicio tiene sus propios estados: aquí se agrupan en los que pide el dashboard
const GRUPOS_MANTENIMIENTO = {
  abiertas: ['OPEN'], enCurso: ['WITHDRAWN', 'IN_PROGRESS', 'READY_FOR_SERVICE'],
  completadas: ['COMPLETED'], canceladas: ['CANCELLED']
};
const GRUPOS_RECOLOCACION = {
  abiertas: ['CREATED', 'ASSIGNED'], enCurso: ['IN_PROGRESS'], completadas: ['COMPLETED'], canceladas: ['CANCELLED']
};
 
let nombresZona = {};      // { 'ZONE-1': 'Triana', ... }
let consultaDemanda = 0;   // número de la última consulta de demanda, para descartar respuestas atrasadas
 
const $ = id => document.getElementById(id);
 
// ── 2. Llamadas HTTP ────────────────────────────────────────────────────────
async function llamar(url) {
  let respuesta;
  try {
    respuesta = await fetch(url);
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
const nombreZona = id => nombresZona[id] || (id === 'UNKNOWN' ? 'Desconocida' : id);
const nombreTipo = tipo => TIPOS[tipo] || tipo;
const franja = hora => `${String(hora).padStart(2, '0')}:00`;
const sumar = (filas, campo) => filas.reduce((total, fila) => total + fila[campo], 0);
 
function elemento(nombre, texto, clase = '') {
  const e = document.createElement(nombre);
  e.textContent = texto;
  e.className = clase;
  return e;
}
 
/** Etiqueta de color para un estado: recibe el par [texto, clase]. */
const etiqueta = ([texto, clase]) => elemento('span', texto, `etiqueta ${clase}`);
 
/** Dibuja una tabla. Los números se alinean a la derecha. */
function pintarTabla(id, columnas, filas, textoVacio) {
  if (filas.length === 0) {
    $(id).textContent = textoVacio;
    return;
  }
  const tabla = document.createElement('table');
  const cabecera = tabla.createTHead().insertRow();
  columnas.forEach((columna, i) => {
    cabecera.append(elemento('th', columna, typeof filas[0][i] === 'number' ? 'numero' : ''));
  });
  const cuerpo = tabla.createTBody();
  for (const fila of filas) {
    const tr = cuerpo.insertRow();
    for (const celda of fila) {
      const td = tr.insertCell();
      td.append(celda);
      if (typeof celda === 'number') td.className = 'numero';
    }
  }
  $(id).replaceChildren(tabla);
}
 
/** Dibuja una fila de cifras grandes a partir de pares [título, valor]. */
function pintarIndicadores(id, indicadores) {
  $(id).replaceChildren(...indicadores.map(([titulo, valor]) => {
    const caja = elemento('div', titulo, 'indicador');
    caja.prepend(elemento('strong', valor));
    return caja;
  }));
}
 
// ── 4. Flota, zonas, órdenes y salud (una sola llamada: /overview) ──────────
async function cargarResumen() {
  const resumen = await llamar(`${API.analytics}/overview`);
  // Si falla una fuente, analytics devuelve null en su bloque y el resto se sigue mostrando
  if (resumen.fleet) {
    pintarIndicadores('flota', Object.entries(ESTADOS_RECURSO)
      .map(([estado, titulo]) => [titulo, resumen.fleet.byState[estado] ?? 0]));
  } else {
    $('flota').textContent = 'Los data marts no están disponibles.';
  }
  if (resumen.fleet && resumen.zones) {
    pintarZonas(resumen.zones, resumen.fleet.byZone);
  } else {
    $('zonas').textContent = 'Los data marts no están disponibles.';
  }
  pintarOrdenes(resumen.orders);
  pintarSalud(resumen.health);
}
 
function pintarZonas(zonas, flotaPorZona) {
  const disponibles = (zoneId, tipo) => sumar(flotaPorZona.filter(f =>
    f.zoneId === zoneId && f.vehicleType === tipo && f.state === 'AVAILABLE'), 'vehicles');
  pintarTabla('zonas',
    ['Zona', 'Estado', 'Bicicletas disponibles', 'Patinetes disponibles', 'Total disponibles', 'Demanda reciente'],
    zonas.map(z => [nombreZona(z.zoneId), etiqueta(ESTADOS_ZONA[z.status]), disponibles(z.zoneId, 'BIKE'),
      disponibles(z.zoneId, 'SCOOTER'), z.available, z.demandAttempts]),
    'Todavía no hay datos de zonas.');
}
 
function pintarOrdenes({ maintenance, relocation }) {
  const fila = (titulo, ordenes, grupos) => [titulo, ...Object.values(grupos).map(estados => ordenes.available
    ? estados.reduce((total, estado) => total + (ordenes.byStatus[estado] ?? 0), 0)
    : 'No disponible')];
  pintarTabla('ordenes', ['Tipo', 'Abiertas', 'En curso', 'Completadas', 'Canceladas'], [
    fila('Mantenimiento', maintenance, GRUPOS_MANTENIMIENTO),
    fila('Recolocación', relocation, GRUPOS_RECOLOCACION)
  ]);
}
 
function pintarSalud(salud) {
  pintarIndicadores('salud', [
    ['Servicios activos', `${salud.servicesUp} de ${salud.servicesTotal}`],
    ['Eventos fallidos', salud.deadLettersAvailable ? salud.failedEvents : 'Sin datos']
  ]);
  pintarTabla('servicios', ['Servicio', 'Estado', 'Respuesta'], salud.services.map(s => [
    s.name, etiqueta(ESTADOS_SERVICIO[s.status] || [s.status, 'aviso']), s.responseMs == null ? '-' : `${s.responseMs} ms`
  ]), 'No hay servicios configurados.');
  pintarTabla('colas', ['Cola', 'Eventos'],
    salud.deadLetterQueues.filter(c => c.messages > 0).map(c => [c.queue, c.messages]),
    salud.deadLettersAvailable ? 'Ningún evento fallido.' : 'No se puede consultar RabbitMQ.');
}
 
// ── 5. Reservas y viajes ────────────────────────────────────────────────────
async function cargarDemanda() {
  const consulta = ++consultaDemanda;
  const filtros = new URLSearchParams({
    hours: $('filtro-horas').value, zoneId: $('filtro-zona').value, vehicleType: $('filtro-tipo').value
  });
  const filas = await llamar(`${API.analytics}/demand?${filtros}`);
  if (consulta !== consultaDemanda) return;   // se ha cambiado un filtro mientras llegaba la respuesta
 
  // Se suman todos los días del periodo en 24 franjas, en la hora local del navegador
  const franjas = Array.from({ length: 24 }, (_, hora) => {
    const deLaHora = filas.filter(f => new Date(f.hourStart).getHours() === hora);
    return { hora, reservas: sumar(deLaHora, 'reservationAttempts'), viajes: sumar(deLaHora, 'ridesStarted') };
  });
  pintarGrafico(franjas);
  pintarTabla('tabla-horas', ['Franja', 'Reservas', 'Viajes'],
    franjas.map(f => [franja(f.hora), f.reservas, f.viajes]));
 
  const grupos = Object.groupBy(filas, f => `${f.zoneId} ${f.vehicleType}`);
  pintarTabla('demanda-zonas', ['Zona', 'Tipo', 'Reservas', 'Viajes'], Object.keys(grupos).sort().map(clave => {
    const grupo = grupos[clave];
    return [nombreZona(grupo[0].zoneId), nombreTipo(grupo[0].vehicleType),
      sumar(grupo, 'reservationAttempts'), sumar(grupo, 'ridesStarted')];
  }), 'No hay reservas ni viajes con estos filtros.');
}
 
function svg(nombre, atributos, texto = '') {
  const e = document.createElementNS('http://www.w3.org/2000/svg', nombre);
  for (const [clave, valor] of Object.entries(atributos)) e.setAttribute(clave, valor);
  e.textContent = texto;
  return e;
}
 
/** Gráfico de barras: dos barras (reservas y viajes) por cada una de las 24 franjas. */
function pintarGrafico(franjas) {
  const ancho = 1040, alto = 240, izquierda = 40, arriba = 10, abajo = 28;
  const base = alto - abajo;
  const paso = (ancho - izquierda) / franjas.length;
  const mayor = Math.max(...franjas.flatMap(f => [f.reservas, f.viajes]));
  // Escala con cuatro divisiones enteras: 1, 2 o 5 por una potencia de 10
  const potencia = 10 ** Math.floor(Math.log10(Math.max(mayor / 4, 1)));
  const division = [1, 2, 5, 10].map(n => n * potencia).find(d => d * 4 >= mayor);
  const y = valor => base - valor / (division * 4) * (base - arriba);
 
  const dibujo = svg('svg', { viewBox: `0 0 ${ancho} ${alto}`, role: 'group', 'aria-label': 'Reservas y viajes por hora' });
  for (let i = 0; i <= 4; i++) {
    const valor = i * division;
    dibujo.append(svg('line', { x1: izquierda, x2: ancho, y1: y(valor), y2: y(valor) }),
      svg('text', { x: izquierda - 8, y: y(valor) + 4, 'text-anchor': 'end' }, valor.toLocaleString('es-ES')));
  }
  for (const f of franjas) {
    const x = izquierda + f.hora * paso;
    const barra = (inicio, valor, clase) => {
      const radio = Math.min(4, base - y(valor));   // esquinas redondeadas solo arriba
      return svg('path', { class: clase, d: `M${inicio},${base} V${y(valor) + radio} q0,${-radio} ${radio},${-radio} `
        + `h${14 - 2 * radio} q${radio},0 ${radio},${radio} V${base} Z` });
    };
    if (f.reservas > 0) dibujo.append(barra(x + paso / 2 - 15, f.reservas, 'reservas'));
    if (f.viajes > 0) dibujo.append(barra(x + paso / 2 + 1, f.viajes, 'viajes'));
    if (f.hora % 2 === 0) {
      dibujo.append(svg('text', { x: x + paso / 2, y: alto - 8, 'text-anchor': 'middle' }, franja(f.hora)));
    }
    // Zona invisible que ocupa toda la franja: muestra el detalle al pasar el ratón o con el tabulador
    const detalle = `${franja(f.hora)}\nReservas: ${f.reservas}\nViajes: ${f.viajes}`;
    const zona = svg('rect', { class: 'franja', x, y: arriba, width: paso, height: base - arriba, tabindex: 0,
      role: 'img', 'aria-label': detalle });
    for (const evento of ['pointerenter', 'focus']) zona.addEventListener(evento, () => mostrarDetalle(zona, detalle));
    for (const evento of ['pointerleave', 'blur']) zona.addEventListener(evento, () => { $('detalle').hidden = true; });
    dibujo.append(zona);
  }
  $('detalle').hidden = true;
  $('grafico').replaceChildren(dibujo);
}
 
function mostrarDetalle(zona, texto) {
  const caja = $('detalle');
  caja.textContent = texto;
  caja.hidden = false;
  const { left, top, width } = zona.getBoundingClientRect();
  const x = left + width / 2 - caja.offsetWidth / 2;
  caja.style.left = `${Math.max(4, Math.min(x, document.documentElement.clientWidth - caja.offsetWidth - 4))}px`;
  caja.style.top = `${Math.max(4, top - caja.offsetHeight)}px`;
}
 
// ── 6. Actualización ────────────────────────────────────────────────────────
async function cargarZonas() {
  const zonas = await llamar(API.zones);
  nombresZona = Object.fromEntries(zonas.map(z => [z.id, z.name]));
  const elegida = $('filtro-zona').value;
  $('filtro-zona').replaceChildren(new Option('Todas', ''), ...zonas.map(z => new Option(z.name, z.id)));
  $('filtro-zona').value = elegida;
}
 
/** Ejecuta las cargas a la vez y avisa de las que fallan. Si una falla, se conservan sus últimos datos. */
async function ejecutar(cargas) {
  const resultados = await Promise.allSettled(cargas.map(cargar => cargar()));
  const errores = new Set(resultados.filter(r => r.status === 'rejected').map(r => r.reason.message));
  $('mensaje').textContent = [...errores].join(' ');
  $('mensaje').hidden = errores.size === 0;
  return errores.size === 0;
}
 
async function actualizar() {
  $('boton-actualizar').disabled = true;
  if (Object.keys(nombresZona).length === 0) {
    await cargarZonas().catch(() => { /* sin catálogo de zonas se muestran sus códigos */ });
  }
  if (await ejecutar([cargarResumen, cargarDemanda])) {
    $('actualizado').textContent = `Actualizado a las ${new Date().toLocaleTimeString('es-ES')}`;
  }
  $('boton-actualizar').disabled = false;
}
 
for (const id of ['filtro-horas', 'filtro-zona', 'filtro-tipo']) {
  $(id).addEventListener('change', () => ejecutar([cargarDemanda]));
}
$('boton-actualizar').addEventListener('click', actualizar);
 
actualizar();
setInterval(actualizar, SEGUNDOS_ACTUALIZACION * 1000);
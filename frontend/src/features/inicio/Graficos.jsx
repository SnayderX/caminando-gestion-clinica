import { useCifraAnimada } from '../../shared/useCifraAnimada.js'

const RADIO = 42
const CIRCUNFERENCIA = 2 * Math.PI * RADIO

/**
 * Anillo de avance del turno: cuantas de las citas del dia ya se atendieron.
 * El arco se llena al llegar (la transicion la apaga «reducir movimiento»);
 * el numero escrito es lo que se lee, el arco solo acompaña.
 */
export function AnilloProgreso({ hechas, total }) {
  const proporcion = total > 0 ? Math.min(hechas / total, 1) : 0
  const mostrada = useCifraAnimada(hechas)
  const etiqueta =
    total > 0
      ? `${hechas} de ${total} citas atendidas`
      : 'Sin citas agendadas hoy'

  return (
    <div className="anillo" role="img" aria-label={etiqueta}>
      <svg className="anillo__grafico" viewBox="0 0 100 100" aria-hidden="true">
        <circle className="anillo__pista" cx="50" cy="50" r={RADIO} />
        <circle
          className="anillo__arco"
          cx="50"
          cy="50"
          r={RADIO}
          strokeDasharray={CIRCUNFERENCIA}
          strokeDashoffset={CIRCUNFERENCIA * (1 - proporcion)}
        />
      </svg>
      <span className="anillo__centro" aria-hidden="true">
        <span className="anillo__cifra">
          {total > 0 ? (mostrada ?? hechas) : '—'}
        </span>
        <span className="anillo__detalle">
          {total > 0 ? `de ${total}` : 'sin citas'}
        </span>
      </span>
    </div>
  )
}

/**
 * Huellas que cruzan la bienvenida: el sello de una clinica de pies. Solo
 * decoran; el lector de pantalla no las anuncia.
 */
export function Huellas({ className = '' }) {
  const huella = (x, y, giro, espejo) => (
    <g
      transform={`translate(${x} ${y}) rotate(${giro}) scale(${espejo ? -1 : 1} 1)`}
    >
      <path d="M0 18c-7 0-10-8-9-17 1-8 5-14 10-14s8 6 8 14c0 9-3 17-9 17Z" />
      <circle cx="-6" cy="-19" r="2.6" />
      <circle cx="-1.5" cy="-21.5" r="2.3" />
      <circle cx="3" cy="-21" r="2.1" />
      <circle cx="7" cy="-18.5" r="1.9" />
      <circle cx="10" cy="-15" r="1.6" />
    </g>
  )
  return (
    <svg
      className={`huellas ${className}`.trim()}
      viewBox="0 0 220 140"
      aria-hidden="true"
    >
      {huella(30, 112, -28, false)}
      {huella(70, 92, -20, true)}
      {huella(112, 76, -32, false)}
      {huella(150, 50, -24, true)}
      {huella(192, 32, -36, false)}
    </svg>
  )
}

const NOMBRES_DIA = [
  'Domingo',
  'Lunes',
  'Martes',
  'Miércoles',
  'Jueves',
  'Viernes',
  'Sábado',
]

/**
 * Citas de cada dia de la semana en barras. Cada barra dice su cifra
 * escrita y su dia completo al lector de pantalla; hoy se resalta.
 * `dias` es `[{ fecha, total, atendidas }]`.
 */
export function GraficoSemana({ dias, hoy }) {
  const maximo = Math.max(1, ...dias.map((dia) => dia.total))
  return (
    <ol className="semana">
      {dias.map((dia) => {
        const fecha = new Date(`${dia.fecha}T12:00:00`)
        const nombre = NOMBRES_DIA[fecha.getDay()]
        const esHoy = dia.fecha === hoy
        const citas = dia.total === 1 ? '1 cita' : `${dia.total} citas`
        return (
          <li
            key={dia.fecha}
            className={`semana__dia${esHoy ? ' semana__dia--hoy' : ''}${
              dia.fecha < hoy ? ' semana__dia--pasado' : ''
            }`}
            aria-label={`${nombre} ${fecha.getDate()}${esHoy ? ' (hoy)' : ''}: ${citas}`}
          >
            <span className="semana__cifra" aria-hidden="true">
              {dia.total}
            </span>
            <span className="semana__columna" aria-hidden="true">
              <span
                className="semana__barra"
                style={{
                  height: `${Math.max((dia.total / maximo) * 100, dia.total > 0 ? 6 : 0)}%`,
                }}
              />
            </span>
            <span className="semana__etiqueta" aria-hidden="true">
              {nombre.slice(0, 3)} {fecha.getDate()}
            </span>
          </li>
        )
      })}
    </ol>
  )
}

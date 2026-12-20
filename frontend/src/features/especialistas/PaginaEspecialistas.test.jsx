import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaEspecialistas from './PaginaEspecialistas.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }

const LUIS = {
  id: 3,
  nombre: 'Luis Mendoza',
  activo: true,
  sedes: [AMERICA],
  especialidades: ['Podología', 'Terapia general'],
}

const INACTIVA = {
  id: 4,
  nombre: 'Prueba Inactiva',
  activo: false,
  sedes: [AMERICA],
  especialidades: [],
}

function renderizarComoAdministrador() {
  return renderizarConSesion(<PaginaEspecialistas />, {
    usuario: ADMINISTRADOR,
    ruta: '/especialistas',
  })
}

describe('PaginaEspecialistas', () => {
  it('abre la agenda de cada activo, muestra el identificador, ordena y filtra por sede y texto', async () => {
    const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids' }
    const CARMEN = {
      ...LUIS,
      id: 5,
      nombre: 'Carmen Aguirre',
      identificadorAcceso: 'caguirre',
      sedes: [KIDS],
    }
    simularApi([
      { ruta: '/api/especialistas', cuerpo: [LUIS, INACTIVA, CARMEN] },
    ])

    renderizarComoAdministrador()
    await screen.findByRole('link', { name: 'Luis Mendoza' })

    const nombres = () =>
      within(screen.getByRole('table'))
        .getAllByRole('rowheader')
        .map((celda) => celda.querySelector('.tabla__nombre').textContent)
    // Alfabetico, la inactiva al final; Carmen lleva su identificador bajo el nombre.
    expect(nombres()).toEqual([
      'Carmen Aguirre',
      'Luis Mendoza',
      'Prueba Inactiva',
    ])
    expect(screen.getByText('caguirre')).toBeInTheDocument()

    expect(
      screen.getByRole('link', { name: 'Ver la agenda de Luis Mendoza' })
    ).toHaveAttribute('href', '/citas?idSede=1&idEspecialista=3')
    // Un inactivo no recibe citas: no tiene columna que abrir.
    expect(
      screen.queryByRole('link', { name: 'Ver la agenda de Prueba Inactiva' })
    ).not.toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Sede'), { target: { value: '2' } })
    expect(nombres()).toEqual(['Carmen Aguirre'])
    expect(screen.getByText('1 de 3')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Sede'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Buscar especialistas'), {
      target: { value: 'terapia' },
    })
    expect(nombres()).toEqual(['Carmen Aguirre', 'Luis Mendoza'])
  })

  it('muestra el estado de carga y luego cada especialista con enlace, especialidades y sedes', async () => {
    simularApi([{ ruta: '/api/especialistas', cuerpo: [LUIS] }])

    renderizarComoAdministrador()

    expect(screen.getByText('Cargando el listado…')).toBeInTheDocument()
    expect(
      await screen.findByRole('link', { name: 'Luis Mendoza' })
    ).toHaveAttribute('href', '/especialistas/3')
    expect(screen.getByText('1 activo de 1.')).toBeInTheDocument()
    expect(screen.getByText('Podología · Terapia general')).toBeInTheDocument()
    expect(screen.getByText('AM')).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: /Nuevo especialista/ })
    ).toHaveAttribute('href', '/especialistas/nuevo')
  })

  it('los inactivos siguen en el listado con su estado y cuentan en el total (ADR-090)', async () => {
    simularApi([{ ruta: '/api/especialistas', cuerpo: [LUIS, INACTIVA] }])

    renderizarComoAdministrador()

    expect(await screen.findByText('1 activo de 2.')).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: /Prueba Inactiva/ })
    ).toHaveAttribute('href', '/especialistas/4')
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    expect(screen.getByText('Sin especialidad')).toBeInTheDocument()
  })

  it('sin ningun especialista avisa de que no se podran agendar citas', async () => {
    simularApi([{ ruta: '/api/especialistas', cuerpo: [] }])

    renderizarComoAdministrador()

    expect(
      await screen.findByText(/Todavía no hay ningún especialista/)
    ).toBeInTheDocument()
    expect(screen.getByText('0 activos de 0.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi([
      {
        ruta: '/api/especialistas',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])

    renderizarComoAdministrador()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    await waitFor(() =>
      expect(screen.queryByText('Cargando el listado…')).not.toBeInTheDocument()
    )
  })

  it('a quien no es Administrador no le pide nada y se lo dice (RB-17)', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaEspecialistas />, {
      usuario: RECEPCION,
      ruta: '/especialistas',
    })

    expect(
      screen.getByText(
        'Tu usuario no tiene acceso a la gestión de especialistas.'
      )
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nuevo especialista/ })
    ).not.toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})

import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { CAJA, errorApi, pagina, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaPacientes from './PaginaPacientes.jsx'

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  celular: '987654321',
  sedeRegistro: { id: 1, codigo: 'AM', nombre: 'América' },
  ultimaCita: null,
}

describe('PaginaPacientes', () => {
  it('muestra el estado de carga y luego el listado con el total', async () => {
    simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([ANA], { totalElementos: 1 }) }])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })

    expect(screen.getByText('Cargando el listado…')).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: /Ana Quispe/ })).toHaveAttribute('href', '/pacientes/3')
    expect(screen.getByText('1 paciente registrado en las tres sedes')).toBeInTheDocument()
    expect(screen.getByText('AM-000001')).toBeInTheDocument()
  })

  it('la columna Archivo lleva el de Caminando y, debajo, el del sistema anterior (2026-12-12)', async () => {
    simularApi([
      {
        ruta: '/api/pacientes',
        cuerpo: pagina(
          [
            { ...ANA, codigoArchivo: 'Q-371', codigoArchivoAnterior: 'Q-592 (América)' },
            { ...ANA, id: 4, codigo: 'AM-000002', nombres: 'Rosa', codigoArchivo: 'Q-372', codigoArchivoAnterior: null },
          ],
          { totalElementos: 2 }
        ),
      },
    ])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })

    expect(await screen.findByRole('columnheader', { name: 'Archivo' })).toBeInTheDocument()
    const ana = screen.getByRole('link', { name: /Ana Quispe/ }).closest('tr')
    expect(ana).toHaveTextContent('Q-371')
    expect(ana).toHaveTextContent('Antes Q-592')
    const rosa = screen.getByRole('link', { name: /Rosa Quispe/ }).closest('tr')
    expect(rosa).toHaveTextContent('Q-372')
    expect(rosa).not.toHaveTextContent('Antes')
  })

  it('busca al escribir, con pausa, y distingue "sin resultados" de "sin pacientes"', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        ruta: '/api/pacientes',
        responder: ({ ruta }) => ({
          cuerpo: ruta.includes('busqueda=zz') ? pagina([]) : pagina([ANA]),
        }),
      },
    ])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })
    await screen.findByText(/Ana Quispe/)

    await usuario.type(screen.getByPlaceholderText(/Buscar por código/), 'zz')

    expect(await screen.findByText('Ningún paciente coincide con la búsqueda')).toBeInTheDocument()
    // Una sola consulta por la busqueda completa, no una por cada letra.
    const busquedas = llamadas.filter((l) => l.ruta.includes('busqueda='))
    expect(busquedas.map((l) => l.ruta)).toEqual([expect.stringContaining('busqueda=zz')])
  })

  it('Caja consulta el listado pero no ve «Registrar paciente» (RF-21, ADR-117)', async () => {
    simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([ANA], { totalElementos: 1 }) }])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes', usuario: CAJA })

    expect(await screen.findByText(/Ana Quispe/)).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /Registrar paciente/ })).not.toBeInTheDocument()
  })

  it('Recepcion sigue viendo «Registrar paciente»', async () => {
    simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([ANA], { totalElementos: 1 }) }])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })

    expect(await screen.findByRole('link', { name: /Registrar paciente/ })).toHaveAttribute(
      'href',
      '/pacientes/nuevo'
    )
  })

  it('sin ningun paciente invita a registrar el primero', async () => {
    simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([]) }])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })

    expect(await screen.findByText('Todavía no hay pacientes registrados')).toBeInTheDocument()
    const enlaces = screen.getAllByRole('link').map((enlace) => enlace.getAttribute('href'))
    expect(enlaces).toContain('/pacientes/nuevo')
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi([
      { ruta: '/api/pacientes', ...errorApi(403, 'acceso_denegado', 'Sin permisos.') },
    ])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    await waitFor(() => expect(screen.queryByText('Cargando el listado…')).not.toBeInTheDocument())
  })

  it('el orden por ultima cita viaja como parametro y vuelve a la primera pagina', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([ANA]) }])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })
    await screen.findByText(/Ana Quispe/)

    await usuario.selectOptions(screen.getByLabelText('Ordenar por última cita'), 'desc')

    await waitFor(() =>
      expect(llamadas.at(-1).ruta).toContain('ordenUltimaCita=desc')
    )
    expect(llamadas.at(-1).ruta).not.toContain('pagina=')
  })

  it('el filtro por sede de registro viaja como parametro y explica el vacio', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        ruta: '/api/sedes',
        cuerpo: [
          { id: 1, codigo: 'AM', nombre: 'América' },
          { id: 2, codigo: 'KI', nombre: 'Kids' },
        ],
      },
      {
        ruta: '/api/pacientes',
        responder: ({ ruta }) => ({
          cuerpo: ruta.includes('idSedeRegistro=2') ? pagina([]) : pagina([ANA]),
        }),
      },
    ])

    renderizarConSesion(<PaginaPacientes />, { ruta: '/pacientes' })
    await screen.findByText(/Ana Quispe/)

    await usuario.selectOptions(screen.getByLabelText('Filtrar por sede de registro'), '2')

    expect(await screen.findByText('Ningún paciente registrado en Kids')).toBeInTheDocument()
    const filtradas = llamadas.filter((l) => l.ruta.includes('idSedeRegistro='))
    expect(filtradas.map((l) => l.ruta)).toEqual([expect.stringContaining('idSedeRegistro=2')])
    expect(filtradas[0].ruta).not.toContain('pagina=')
  })
})

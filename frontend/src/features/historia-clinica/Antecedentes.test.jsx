import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import Antecedentes from './Antecedentes.jsx'

const CATALOGO = {
  condiciones: [
    { codigo: 'DIABETES', nombre: 'Diabetes' },
    { codigo: 'HIPERTENSION', nombre: 'Hipertensión' },
  ],
  alergias: [{ codigo: 'LATEX', nombre: 'Látex' }],
}

const VACIOS = {
  condiciones: [],
  alergias: [],
  alergiaOtra: null,
  medicacionActual: null,
  antecedentesOtros: null,
  observaciones: null,
  peso: null,
  estatura: null,
  modificadoEn: null,
  modificadoPor: null,
}

const REGISTRADOS = {
  ...VACIOS,
  condiciones: [{ codigo: 'DIABETES', nombre: 'Diabetes' }],
  alergias: [{ codigo: 'LATEX', nombre: 'Látex' }],
  alergiaOtra: 'Mariscos',
  medicacionActual: 'Metformina 850 mg',
  modificadoEn: '2026-09-02T15:00:00Z',
  modificadoPor: 'Rocío Vargas',
}

function renderizar(antecedentes, { puedeEditar = true } = {}) {
  const alGuardar = vi.fn()
  renderizarConSesion(
    <Antecedentes
      idPaciente={3}
      antecedentes={antecedentes}
      catalogo={CATALOGO}
      token="token-de-prueba"
      puedeEditar={puedeEditar}
      alGuardar={alGuardar}
    />
  )
  return { alGuardar }
}

describe('Antecedentes', () => {
  it('muestra condiciones, alergias, textos y quien lo actualizo', () => {
    renderizar(REGISTRADOS)

    expect(screen.getByText('Diabetes')).toBeInTheDocument()
    expect(screen.getByText('Alergia: Látex')).toBeInTheDocument()
    expect(screen.getByText('Alergia: Mariscos')).toBeInTheDocument()
    expect(screen.getByText('Metformina 850 mg')).toBeInTheDocument()
    expect(screen.getByText(/Actualizado por Rocío Vargas/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Editar' })).toBeInTheDocument()
  })

  it('sin antecedentes lo dice, ofrece registrarlos y oculta el boton a quien no puede', () => {
    renderizar(VACIOS)
    expect(screen.getByText('Sin antecedentes registrados.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Registrar' })).toBeInTheDocument()
  })

  it('Caja solo ve', () => {
    renderizar(REGISTRADOS, { puedeEditar: false })
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })

  it('guarda el bloque entero y devuelve lo guardado a la ficha', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/pacientes/3/historia-clinica/antecedentes',
        responder: ({ cuerpo }) => ({
          cuerpo: {
            ...VACIOS,
            condiciones: cuerpo.codigosCondiciones.map((codigo) => ({ codigo, nombre: codigo })),
            modificadoPor: 'Rocío Vargas',
            modificadoEn: '2026-09-02T15:00:00Z',
          },
        }),
      },
    ])
    const { alGuardar } = renderizar(VACIOS)

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }))
    await usuario.click(screen.getByLabelText('Hipertensión'))
    await usuario.click(screen.getByLabelText('Látex'))
    await usuario.type(screen.getByLabelText('Medicación actual'), 'Losartán 50 mg')
    await usuario.click(screen.getByRole('button', { name: 'Guardar antecedentes' }))

    await waitFor(() => expect(alGuardar).toHaveBeenCalled())
    expect(llamadas[0].cuerpo).toEqual({
      codigosCondiciones: ['HIPERTENSION'],
      codigosAlergias: ['LATEX'],
      alergiaOtra: null,
      medicacionActual: 'Losartán 50 mg',
      antecedentesOtros: null,
      observaciones: null,
      peso: null,
      estatura: null,
    })
    expect(alGuardar.mock.calls[0][0].modificadoPor).toBe('Rocío Vargas')
    // Vuelve a la vista, sin el formulario.
    expect(screen.queryByRole('button', { name: 'Guardar antecedentes' })).not.toBeInTheDocument()
  })

  it('muestra el peso, la estatura y el IMC calculado (ADR-126)', () => {
    renderizar({ ...REGISTRADOS, peso: 65.5, estatura: 1.62 })

    expect(screen.getByText('65.5 kg')).toBeInTheDocument()
    expect(screen.getByText('1.62 m')).toBeInTheDocument()
    // 65.5 / 1.62² = 24.96
    expect(screen.getByText('IMC')).toBeInTheDocument()
    expect(screen.getByText('25.0')).toBeInTheDocument()
  })

  it('envia peso y estatura como numeros, acepta coma decimal y calcula el IMC al escribir', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/pacientes/3/historia-clinica/antecedentes',
        responder: () => ({ cuerpo: { ...VACIOS, peso: 80, estatura: 1.75 } }),
      },
    ])
    const { alGuardar } = renderizar(VACIOS)

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }))
    expect(screen.getByText('El IMC se calcula con el peso y la estatura.')).toBeInTheDocument()
    await usuario.type(screen.getByLabelText('Peso (kg)'), '80')
    await usuario.type(screen.getByLabelText('Estatura (m)'), '1,75')
    // 80 / 1.75² = 26.12
    expect(screen.getByText('IMC 26.1')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Guardar antecedentes' }))

    await waitFor(() => expect(alGuardar).toHaveBeenCalled())
    expect(llamadas[0].cuerpo).toMatchObject({ peso: 80, estatura: 1.75 })
  })

  it('al editar trae el peso y la estatura guardados, y borrarlos los envia como nulos', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/pacientes/3/historia-clinica/antecedentes',
        responder: () => ({ cuerpo: VACIOS }),
      },
    ])
    renderizar({ ...REGISTRADOS, peso: 65.5, estatura: 1.62 })

    await usuario.click(screen.getByRole('button', { name: 'Editar' }))
    expect(screen.getByLabelText('Peso (kg)')).toHaveValue('65.5')
    expect(screen.getByLabelText('Estatura (m)')).toHaveValue('1.62')
    await usuario.clear(screen.getByLabelText('Peso (kg)'))
    await usuario.clear(screen.getByLabelText('Estatura (m)'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar antecedentes' }))

    await waitFor(() => expect(llamadas).toHaveLength(1))
    expect(llamadas[0].cuerpo).toMatchObject({ peso: null, estatura: null })
  })

  it('muestra el rechazo del backend sin salir del formulario', async () => {
    const usuario = userEvent.setup()
    simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/pacientes/3/historia-clinica/antecedentes',
        ...errorApi(403, 'acceso_denegado', 'x'),
      },
    ])
    renderizar(VACIOS)

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }))
    await usuario.click(screen.getByRole('button', { name: 'Guardar antecedentes' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.getByRole('button', { name: 'Guardar antecedentes' })).toBeInTheDocument()
  })
})

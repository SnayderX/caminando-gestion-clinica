import js from '@eslint/js'
import react from 'eslint-plugin-react'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import globals from 'globals'
import prettierConfig from 'eslint-config-prettier'

export default [
  { ignores: ['dist', 'node_modules'] },
  js.configs.recommended,
  {
    files: ['**/*.{js,jsx}'],
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: 'module',
      parserOptions: {
        ecmaFeatures: { jsx: true },
      },
      globals: {
        ...globals.browser,
        ...globals.node,
      },
    },
    plugins: {
      react,
      'react-hooks': reactHooks,
      'react-refresh': reactRefresh,
    },
    settings: {
      react: { version: 'detect' },
    },
    rules: {
      ...react.configs.recommended.rules,
      ...react.configs['jsx-runtime'].rules,
      ...reactHooks.configs.recommended.rules,
      'react-refresh/only-export-components': [
        'warn',
        { allowConstantExport: true },
      ],
      // El proyecto no usa PropTypes: la comprobacion de tipos del frontend
      // sigue pendiente de decision, y declararlos a mano duplicaria las
      // firmas de cada componente sin aportar garantia real.
      'react/prop-types': 'off',
    },
  },
  {
    // Las pruebas y sus ayudas no pasan por Fast Refresh: pueden mezclar
    // componentes con funciones en un mismo archivo.
    files: ['**/*.test.{js,jsx}', 'src/pruebas/**'],
    rules: { 'react-refresh/only-export-components': 'off' },
  },
  prettierConfig,
]

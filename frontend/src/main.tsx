/**
 * main component/module.
 * This module has no dedicated props contract.
 * API integration: no direct HTTP calls are made in this module.
 */
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)

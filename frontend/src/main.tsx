import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import './styles.css'
import Login from './pages/Login'
import Einladung from './pages/Einladung'
import AppRahmen from './pages/AppRahmen'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/einladung/:token" element={<Einladung />} />
        <Route path="/*" element={<AppRahmen />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>,
)

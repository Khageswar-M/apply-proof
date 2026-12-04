import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { BrowserRouter, Routes, Route, Navigate, Outlet } from 'react-router-dom'

import LandingPage from './components/screens/LandingPageScreen'
import AuthScreen from './components/screens/AuthScreen'
import ApplicationsScreen from './components/screens/ApplicationsScreen'
import { logoutSucceeded, restoreSession } from './components/redux/appSlice'
import { AUTH_SESSION_EXPIRED_EVENT } from './components/api/authSessionEvents'

import Dashboard from './components/pages/dashboard/components/dashboardPages/Dashboard'
import Applications from './components/pages/dashboard/components/applicationsPages/Applications'
import AddApplication from './components/pages/dashboard/components/addApplication/AddApplication'
import Analytics from './components/pages/dashboard/components/analyticsPages/Analytics'
import Settings from './components/pages/dashboard/components/settingsPages/Settings'

const RequireAuth = () => {
  const authStatus = useSelector((state) => state.app.authStatus)

  if (authStatus === 'checking') {
    return <div role='status'>Checking your session...</div>
  }

  if (authStatus !== 'authenticated') {
    return <Navigate to='/login' replace />
  }

  return <Outlet />
}

const AppRoutes = () => {
  const dispatch = useDispatch()

  useEffect(() => {
    dispatch(restoreSession())
  }, [dispatch])

  useEffect(() => {
    const handleSessionExpired = () => {
      dispatch(logoutSucceeded())
      localStorage.removeItem('userId')
      localStorage.removeItem('email')
    }

    window.addEventListener(AUTH_SESSION_EXPIRED_EVENT, handleSessionExpired)
    return () => window.removeEventListener(AUTH_SESSION_EXPIRED_EVENT, handleSessionExpired)
  }, [dispatch])

  return (
    <div className='app-container'>
      <Routes>
        <Route path='/' element={<LandingPage />} />
        <Route path='/login' element={<AuthScreen />} />

        <Route element={<RequireAuth />}>
          <Route element={<ApplicationsScreen />}>
            <Route path='/dashboard' element={<Dashboard />} />
            <Route path='/applications' element={<Applications />} />
            <Route path='/add-application' element={<AddApplication />} />
            <Route path='/analytics' element={<Analytics />} />
            <Route path='/settings' element={<Settings />} />
          </Route>
        </Route>

        <Route path='*' element={<Navigate to='/dashboard' replace />} />
      </Routes>
    </div>
  )
}

const DesktopOnlyNotice = () => (
  <main className='flex min-h-screen w-full items-center justify-center bg-canvas p-4 sm:p-6'>
    <section
      aria-labelledby='desktop-only-title'
      className='w-full max-w-lg rounded-2xl border border-line bg-white p-6 text-center shadow-sm sm:p-8'
    >
      <h1 id='desktop-only-title' className='text-xl font-bold text-neutral-900 sm:text-2xl'>
        Mobile and tablet access is under development
      </h1>
      <p className='mt-3 text-sm leading-relaxed text-neutral-600 sm:text-base'>
        Please use a desktop or laptop to access ApplyProof for now. Thank you
        for your cooperation and understanding.
      </p>
    </section>
  </main>
)

const DESKTOP_MEDIA_QUERY = '(min-width: 1200px)'

const App = () => {
  const [isDesktop, setIsDesktop] = useState(
    () => window.matchMedia(DESKTOP_MEDIA_QUERY).matches
  )

  useEffect(() => {
    const desktopQuery = window.matchMedia(DESKTOP_MEDIA_QUERY)
    const updateViewport = (event) => setIsDesktop(event.matches)

    desktopQuery.addEventListener('change', updateViewport)

    return () => desktopQuery.removeEventListener('change', updateViewport)
  }, [])

  if (!isDesktop) {
    return <DesktopOnlyNotice />
  }

  return (
    <BrowserRouter>
      <AppRoutes />
    </BrowserRouter>
  )
}

export default App
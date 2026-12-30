import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './app.jsx';
import { ErrorBoundary } from './components/error-boundary.jsx';
import { initializePlatformShell } from './platform/index.js';
import './index.css';

initializePlatformShell();

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ErrorBoundary>
      <App />
    </ErrorBoundary>
  </StrictMode>,
);

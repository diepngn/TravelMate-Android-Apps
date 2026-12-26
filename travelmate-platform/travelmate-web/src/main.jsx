import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import './styles/legacy/style.css';
import './styles/legacy/travel.css';
import './styles/legacy/news.css';
import './styles/legacy/voucher.css';
import './styles/legacy/contact.css';
import './styles/legacy/mybooking.css';
import './styles/legacy/booking.css';
import './styles/legacy/auth.css';
import './styles/legacy/inline-pages.css';
import './styles/tours-web.css';
import App from './App.jsx';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>
);

import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/api';
import toast from 'react-hot-toast';

const GIS_SCRIPT_URL = 'https://accounts.google.com/gsi/client';

export default function GoogleAuthButton({ mode = 'signin', adminInviteCode = '' }) {
  const navigate = useNavigate();
  const { login } = useAuth();
  const buttonContainerRef = useRef(null);
  const [clientId, setClientId] = useState(() => import.meta.env.VITE_GOOGLE_CLIENT_ID || '');
  const [loading, setLoading] = useState(false);

  const inviteRef = useRef(adminInviteCode);
  useEffect(() => {
    inviteRef.current = adminInviteCode;
  }, [adminInviteCode]);

  useEffect(() => {
    if (clientId) return;
    let active = true;
    authApi.providers()
      .then((res) => {
        if (active && res.data?.googleEnabled && res.data?.googleClientId) {
          setClientId(res.data.googleClientId);
        }
      })
      .catch(() => {});
    return () => { active = false; };
  }, [clientId]);

  useEffect(() => {
    if (!clientId || !buttonContainerRef.current) return;

    const handleCredentialResponse = async (response) => {
      if (!response?.credential) return;
      setLoading(true);
      try {
        const payload = { idToken: response.credential };
        if (inviteRef.current?.trim()) {
          payload.adminInviteCode = inviteRef.current.trim();
        }
        const res = await authApi.google(payload);
        login(res.data);
        toast.success(`Welcome, ${res.data.user.name}!`);
        navigate('/dashboard');
      } catch (err) {
        toast.error(err.response?.data?.error || 'Google authentication failed');
      } finally {
        setLoading(false);
      }
    };

    const renderGoogleButton = () => {
      if (!window.google?.accounts?.id || !buttonContainerRef.current) return;
      window.google.accounts.id.initialize({
        client_id: clientId,
        callback: handleCredentialResponse,
      });
      buttonContainerRef.current.innerHTML = '';
      window.google.accounts.id.renderButton(buttonContainerRef.current, {
        type: 'standard',
        theme: 'outline',
        size: 'large',
        text: mode === 'signup' ? 'signup_with' : 'signin_with',
        shape: 'rectangular',
        width: 340,
      });
    };

    const existingScript = document.querySelector(`script[src="${GIS_SCRIPT_URL}"]`);
    if (existingScript) {
      if (window.google?.accounts?.id) {
        renderGoogleButton();
      } else {
        existingScript.addEventListener('load', renderGoogleButton, { once: true });
      }
      return;
    }

    const script = document.createElement('script');
    script.src = GIS_SCRIPT_URL;
    script.async = true;
    script.defer = true;
    script.onload = renderGoogleButton;
    document.head.appendChild(script);
  }, [clientId, mode, login, navigate]);

  return (
    <div style={{ marginTop: '1.25rem' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem', marginBottom: '1rem' }}>
        <div style={{ flex: 1, height: '1px', background: 'var(--border)' }} />
        <span style={{ fontSize: '0.78rem', fontWeight: 600, color: 'var(--text-muted)', textTransform: 'uppercase' }}>
          or
        </span>
        <div style={{ flex: 1, height: '1px', background: 'var(--border)' }} />
      </div>

      {clientId ? (
        <div
          ref={buttonContainerRef}
          style={{
            display: 'flex',
            justifyContent: 'center',
            minHeight: '42px',
            opacity: loading ? 0.6 : 1,
            pointerEvents: loading ? 'none' : 'auto',
          }}
        />
      ) : (
        <button
          type="button"
          className="btn btn-ghost w-full"
          onClick={() => toast.error('Set GOOGLE_CLIENT_ID on the backend (or VITE_GOOGLE_CLIENT_ID) to enable Google Sign-In.')}
        >
          <GoogleIcon />
          {mode === 'signup' ? 'Sign up with Google' : 'Sign in with Google'}
        </button>
      )}
    </div>
  );
}

function GoogleIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
      <path fill="#4285F4" d="M23.745 12.27c0-.79-.07-1.54-.19-2.27H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-8.97z" />
      <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24z" />
      <path fill="#FBBC05" d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14z" />
      <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96z" />
    </svg>
  );
}

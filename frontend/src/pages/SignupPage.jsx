import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/api';
import GoogleAuthButton from '../components/GoogleAuthButton';
import toast from 'react-hot-toast';
import { Rocket, User, Mail, Lock, KeyRound, ArrowRight, Eye, EyeOff, Check } from 'lucide-react';

export default function SignupPage() {
  const navigate = useNavigate();
  const { login } = useAuth();
  const [form, setForm] = useState({ name: '', email: '', password: '', adminInviteCode: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [showInvite, setShowInvite] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const hasMinLen = form.password.length >= 8;
  const hasLetter = /[A-Za-z]/.test(form.password);
  const hasDigit = /\d/.test(form.password);
  const isPasswordValid = hasMinLen && hasLetter && hasDigit;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!isPasswordValid) {
      setError('Password must be at least 8 characters and include a letter and a number.');
      return;
    }
    setLoading(true);
    try {
      const payload = {
        name: form.name,
        email: form.email,
        password: form.password,
      };
      if (form.adminInviteCode.trim()) {
        payload.adminInviteCode = form.adminInviteCode.trim();
      }
      const res = await authApi.signup(payload);
      login(res.data);
      toast.success(`Account created! Welcome, ${res.data.user.name}!`);
      navigate('/dashboard');
    } catch (err) {
      setError(err.response?.data?.error || 'Registration failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-logo">
          <div className="auth-logo-icon">
            <Rocket size={30} color="#fff" />
          </div>
          <h1 className="auth-title">Create <span className="text-gradient">Account</span></h1>
          <p className="auth-subtitle">Join your team workspace</p>
        </div>

        <form onSubmit={handleSubmit} className="auth-form">
          {error && (
            <div style={{
              background: '#fef2f2',
              border: '1px solid #fecaca',
              borderRadius: '10px',
              padding: '0.85rem 1rem',
              fontSize: '0.85rem',
              color: '#dc2626',
              fontWeight: 600,
              textAlign: 'center',
              marginBottom: '1.25rem',
            }}>
              {error}
            </div>
          )}

          <div className="form-group">
            <label className="form-label" htmlFor="signup-name">Full Name</label>
            <div className="input-with-icon">
              <User size={18} className="input-icon-left" />
              <input
                id="signup-name"
                type="text"
                autoComplete="name"
                className="form-input"
                style={{ paddingLeft: '2.75rem' }}
                placeholder="Ex. John Doe"
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                minLength={2}
                maxLength={50}
                required
              />
            </div>
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="signup-email">Email Address</label>
            <div className="input-with-icon">
              <Mail size={18} className="input-icon-left" />
              <input
                id="signup-email"
                type="email"
                autoComplete="email"
                className="form-input"
                style={{ paddingLeft: '2.75rem' }}
                placeholder="you@example.com"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="signup-password">Password</label>
            <div className="input-with-icon">
              <Lock size={18} className="input-icon-left" />
              <input
                id="signup-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className="form-input"
                style={{ paddingLeft: '2.75rem', paddingRight: '2.75rem' }}
                placeholder="Min. 8 chars (letters & numbers)"
                value={form.password}
                onChange={(e) => setForm({ ...form, password: e.target.value })}
                required
              />
              <button
                type="button"
                className="password-toggle-btn"
                onClick={() => setShowPassword((v) => !v)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
              >
                {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>
            <div style={{ display: 'flex', gap: '0.85rem', flexWrap: 'wrap', marginTop: '0.35rem', fontSize: '0.75rem' }}>
              <RuleCheck met={hasMinLen} label="8+ chars" />
              <RuleCheck met={hasLetter} label="Letter" />
              <RuleCheck met={hasDigit} label="Number" />
            </div>
          </div>

          <div style={{ marginBottom: '1rem' }}>
            <button
              type="button"
              onClick={() => setShowInvite((v) => !v)}
              style={{
                background: 'none',
                border: 'none',
                color: 'var(--text-secondary)',
                fontSize: '0.8rem',
                fontWeight: 600,
                cursor: 'pointer',
                padding: 0,
              }}
            >
              {showInvite ? '− Hide admin invite code' : '+ Have an admin invite code?'}
            </button>
            {showInvite && (
              <div className="input-with-icon" style={{ marginTop: '0.5rem' }}>
                <KeyRound size={16} className="input-icon-left" />
                <input
                  type="password"
                  className="form-input"
                  style={{ paddingLeft: '2.6rem' }}
                  placeholder="Optional admin invite code"
                  value={form.adminInviteCode}
                  onChange={(e) => setForm({ ...form, adminInviteCode: e.target.value })}
                />
              </div>
            )}
          </div>

          <button type="submit" className="btn btn-primary w-full btn-lg" disabled={loading}>
            {loading ? 'Creating account...' : (
              <span style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                Sign Up <ArrowRight size={18} />
              </span>
            )}
          </button>
        </form>

        <GoogleAuthButton mode="signup" adminInviteCode={form.adminInviteCode} />

        <div style={{ marginTop: '1.75rem', textAlign: 'center', fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
          Already have an account?{' '}
          <Link to="/login" style={{ color: 'var(--accent)', fontWeight: 700, textDecoration: 'none' }}>Sign In</Link>
        </div>
      </div>
    </div>
  );
}

function RuleCheck({ met, label }) {
  return (
    <span style={{
      display: 'inline-flex',
      alignItems: 'center',
      gap: '0.25rem',
      color: met ? '#059669' : 'var(--text-muted)',
      fontWeight: met ? 600 : 500,
    }}>
      <Check size={12} /> {label}
    </span>
  );
}

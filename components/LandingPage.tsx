import React, { useState } from 'react';
import { Role, UserSession, Department } from '../types';
import {
  GraduationCap,
  ShieldCheck,
  Briefcase,
  UserRoundSearch,
  ArrowLeft,
  Lock,
  User as UserIcon,
  Eye,
  EyeOff,
} from 'lucide-react';
import { login } from '../services/authApi';
import { ApiError, setAuthToken } from '../services/apiClient';

interface LandingPageProps {
  onLogin: (session: UserSession) => void;
  notice?: string;
}

const LandingPage: React.FC<LandingPageProps> = ({ onLogin, notice }) => {
  const [selectedRole, setSelectedRole] = useState<Role | null>(null);
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleSelectRole = (role: Role) => {
    setSelectedRole(role);
    setError('');
  };

  const handleBackToSelection = () => {
    setSelectedRole(null);
    setError('');
    setPassword('');
    setShowPassword(false);
  };

  const handleLoginSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    const trimmedLoginId = loginId.trim();
    if (!trimmedLoginId) {
      setError('Please enter your Login ID.');
      return;
    }

    if (!password) {
      setError('Please enter your password.');
      return;
    }

    setIsSubmitting(true);
    try {
      const response = await login({
        loginId: trimmedLoginId,
        password,
      });

      setAuthToken(response.token);

      onLogin({
        id: response.loginId,
        name: response.name,
        role: response.role,
        department: response.department ? (response.department as Department) : undefined,
        year: response.year,
        firstLogin: Boolean(response.firstLogin),
      });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 401) {
          setError(
            err.code === 'ACCOUNT_DISABLED'
              ? 'This account is disabled. Please contact an administrator.'
              : 'Invalid Login ID or password.'
          );
        } else {
          setError(err.message);
        }
      } else {
        setError('Unable to sign in right now. Please try again.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  if (selectedRole) {
    return (
      <div className="max-w-md mx-auto py-12 animate-in fade-in slide-in-from-bottom-4 duration-500">
        <button
          type="button"
          onClick={handleBackToSelection}
          className="flex items-center text-slate-500 hover:text-slate-900 mb-8 font-semibold transition-colors"
        >
          <ArrowLeft className="h-5 w-5 mr-2" />
          Back to Selection
        </button>

        <div className="bg-white p-8 rounded-[2.5rem] shadow-2xl border border-slate-100">
          <div className="text-center mb-8">
            <h2 className="text-2xl font-black text-slate-900 uppercase tracking-tighter">
              {selectedRole} Login
            </h2>
            <p className="text-slate-500 text-sm mt-1">Enter your institutional credentials</p>
          </div>

          {notice && (
            <p
              role="status"
              className="mb-6 text-amber-800 text-xs font-semibold text-center bg-amber-50 p-3 rounded-xl border border-amber-100"
            >
              {notice}
            </p>
          )}

          <form onSubmit={handleLoginSubmit} noValidate className="space-y-6">
            <div className="space-y-2">
              <label
                htmlFor="login-id"
                className="text-[10px] font-black text-slate-400 uppercase tracking-widest ml-1"
              >
                Login ID
              </label>
              <div className="relative">
                <UserIcon className="absolute left-4 top-4 h-5 w-5 text-slate-400" />
                <input
                  id="login-id"
                  type="text"
                  value={loginId}
                  onChange={(e) => setLoginId(e.target.value)}
                  disabled={isSubmitting}
                  className="w-full pl-12 pr-4 py-4 bg-slate-50 border border-slate-200 rounded-2xl focus:ring-2 focus:ring-blue-600 outline-none transition-all font-bold disabled:opacity-60"
                  placeholder="Enter your Login ID"
                  autoComplete="username"
                />
              </div>
            </div>

            <div className="space-y-2">
              <label
                htmlFor="login-password"
                className="text-[10px] font-black text-slate-400 uppercase tracking-widest ml-1"
              >
                Password
              </label>
              <div className="relative">
                <Lock className="absolute left-4 top-4 h-5 w-5 text-slate-400" />
                <input
                  id="login-password"
                  type={showPassword ? 'text' : 'password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  disabled={isSubmitting}
                  className="w-full pl-12 pr-12 py-4 bg-slate-50 border border-slate-200 rounded-2xl focus:ring-2 focus:ring-blue-600 outline-none transition-all font-bold disabled:opacity-60"
                  placeholder="••••••••"
                  autoComplete="current-password"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="absolute right-4 top-4 text-slate-400 hover:text-slate-700 transition-colors"
                >
                  {showPassword ? <EyeOff className="h-5 w-5" /> : <Eye className="h-5 w-5" />}
                </button>
              </div>
            </div>

            {error && (
              <p
                role="alert"
                className="text-red-500 text-xs font-bold text-center bg-red-50 p-3 rounded-xl border border-red-100"
              >
                {error}
              </p>
            )}

            <button
              type="submit"
              disabled={isSubmitting}
              className="w-full py-5 bg-slate-900 text-white rounded-2xl font-black uppercase tracking-[0.2em] text-xs hover:bg-slate-800 transition-all shadow-xl shadow-slate-200 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {isSubmitting ? 'Authenticating...' : 'Authenticate'}
            </button>
          </form>
        </div>
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto py-12">
      <div className="text-center mb-16">
        <h1 className="text-4xl md:text-5xl font-extrabold text-slate-900 mb-4 tracking-tighter">
          CampusCare Governance
        </h1>
        <p className="text-xl text-slate-600">
          Hierarchical Grievance Resolution for High-Performance Institutions.
        </p>
      </div>

      {notice && (
        <div
          role="status"
          className="max-w-xl mx-auto mb-8 text-amber-800 text-sm font-semibold text-center bg-amber-50 p-4 rounded-2xl border border-amber-100"
        >
          {notice}
        </div>
      )}

      <div className="grid md:grid-cols-2 lg:grid-cols-4 gap-6">
        {/* Student Portal */}
        <div className="bg-white p-6 rounded-2xl shadow-sm border border-slate-100 hover:shadow-lg transition-all text-center flex flex-col">
          <div className="bg-blue-50 w-14 h-14 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <GraduationCap className="h-7 w-7 text-blue-600" />
          </div>
          <h2 className="text-lg font-bold mb-1">Student</h2>
          <p className="text-slate-500 mb-6 text-sm flex-grow">Submit & track grievances from your department.</p>
          <button
            onClick={() => handleSelectRole(Role.STUDENT)}
            className="w-full py-2.5 px-4 bg-blue-600 text-white rounded-xl font-semibold hover:bg-blue-700 transition-colors text-sm"
          >
            Access Portal
          </button>
        </div>

        {/* Mentor Portal */}
        <div className="bg-white p-6 rounded-2xl shadow-sm border border-slate-100 hover:shadow-lg transition-all text-center flex flex-col">
          <div className="bg-emerald-50 w-14 h-14 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <Briefcase className="h-7 w-7 text-emerald-600" />
          </div>
          <h2 className="text-lg font-bold mb-1">Mentor</h2>
          <p className="text-slate-500 mb-6 text-sm flex-grow">Maintenance, Administration, or Academic Mentor.</p>
          <button
            onClick={() => handleSelectRole(Role.MENTOR)}
            className="w-full py-2.5 px-4 bg-emerald-600 text-white rounded-xl font-semibold hover:bg-emerald-700 transition-colors text-sm"
          >
            Access Portal
          </button>
        </div>

        {/* HOD Portal */}
        <div className="bg-white p-6 rounded-2xl shadow-sm border border-slate-100 hover:shadow-lg transition-all text-center flex flex-col">
          <div className="bg-amber-50 w-14 h-14 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <UserRoundSearch className="h-7 w-7 text-amber-600" />
          </div>
          <h2 className="text-lg font-bold mb-1">HOD Office</h2>
          <p className="text-slate-500 mb-6 text-sm flex-grow">Handles Mentor-Related & Academic escalations.</p>
          <button
            onClick={() => handleSelectRole(Role.HOD)}
            className="w-full py-2.5 px-4 bg-amber-600 text-white rounded-xl font-semibold hover:bg-amber-700 transition-colors text-sm"
          >
            Access Portal
          </button>
        </div>

        {/* Admin Portal */}
        <div className="bg-white p-6 rounded-2xl shadow-sm border border-slate-100 hover:shadow-lg transition-all text-center flex flex-col">
          <div className="bg-purple-50 w-14 h-14 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <ShieldCheck className="h-7 w-7 text-purple-600" />
          </div>
          <h2 className="text-lg font-bold mb-1">Principal Office</h2>
          <p className="text-slate-500 mb-6 text-sm flex-grow">Final escalation authority & institution oversight.</p>
          <button
            onClick={() => handleSelectRole(Role.ADMIN)}
            className="w-full py-2.5 px-4 bg-purple-600 text-white rounded-xl font-semibold hover:bg-purple-700 transition-colors text-sm"
          >
            Access Portal
          </button>
        </div>
      </div>
    </div>
  );
};

export default LandingPage;

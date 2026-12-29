import { create } from 'zustand';
import type { LoginDTO, LoginVO, RegisterDTO } from '@/types';
import { login as loginApi, register as registerApi } from '@/services/auth';

interface AuthState {
  token: string | null;
  user: LoginVO | null;
  isAuthenticated: boolean;
  login: (dto: LoginDTO) => Promise<void>;
  register: (dto: RegisterDTO) => Promise<void>;
  logout: () => void;
  init: () => void;
}

const readStoredAuth = (): Pick<AuthState, 'token' | 'user' | 'isAuthenticated'> => {
  const token = localStorage.getItem('token');
  const userStr = localStorage.getItem('user');
  if (!token || !userStr) {
    return { token: null, user: null, isAuthenticated: false };
  }
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    if (payload.exp && payload.exp * 1000 <= Date.now()) {
      throw new Error('token expired');
    }
    const user = JSON.parse(userStr) as LoginVO;
    return { token, user, isAuthenticated: true };
  } catch {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    return { token: null, user: null, isAuthenticated: false };
  }
};

const initialAuth = readStoredAuth();

export const useAuthStore = create<AuthState>((set) => ({
  token: initialAuth.token,
  user: initialAuth.user,
  isAuthenticated: initialAuth.isAuthenticated,

  init: () => {
    set(readStoredAuth());
  },

  login: async (dto) => {
    try {
      const result = await loginApi(dto);
      if (result.code === 200) {
        const { token, id, username, role } = result.data;
        const user = { token, id, username, role } as LoginVO;
        localStorage.setItem('token', token);
        localStorage.setItem('user', JSON.stringify({ id, username, role }));
        set({ token, user, isAuthenticated: true });
      } else {
        throw new Error(result.message);
      }
    } catch (error: any) {
      if (error.message) {
        throw new Error(error.message);
      } else if (error.response?.data?.message) {
        throw new Error(error.response.data.message);
      } else if (error.data?.message) {
        throw new Error(error.data.message);
      } else {
        throw new Error('登录失败');
      }
    }
  },

  register: async (dto) => {
    const result = await registerApi(dto);
    if (result.code !== 200) {
      throw new Error(result.message);
    }
  },

  logout: () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    set({ token: null, user: null, isAuthenticated: false });
  },
}));

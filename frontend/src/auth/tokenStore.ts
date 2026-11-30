// Access token storage. See docs/adr/0001-auth-token-storage.md for why this is sessionStorage.
const KEY = 'ledgerly.accessToken';

export function getToken(): string | null {
  try {
    return sessionStorage.getItem(KEY);
  } catch {
    return null;
  }
}

export function setToken(token: string): void {
  try {
    sessionStorage.setItem(KEY, token);
  } catch {
    // Storage unavailable (private mode, blocked): the session simply won't survive a reload.
  }
}

export function clearToken(): void {
  try {
    sessionStorage.removeItem(KEY);
  } catch {
    // ignore
  }
}

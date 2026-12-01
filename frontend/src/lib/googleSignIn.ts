/**
 * "Continue with Google" through Firebase Auth. The Firebase web config values are public by design
 * (they identify the project; they are not secrets) and are set at build time:
 *   VITE_FIREBASE_API_KEY, VITE_FIREBASE_AUTH_DOMAIN, VITE_FIREBASE_PROJECT_ID, VITE_FIREBASE_APP_ID
 * The Firebase SDK is loaded only when the button is clicked.
 */
const config = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY as string | undefined,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN as string | undefined,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID as string | undefined,
  appId: import.meta.env.VITE_FIREBASE_APP_ID as string | undefined,
};

export function googleSignInConfigured(): boolean {
  return Boolean(config.apiKey && config.authDomain && config.projectId);
}

/** Opens Google's account picker and returns a Firebase ID token for the backend to verify. */
export async function getGoogleIdToken(): Promise<string> {
  const [{ initializeApp, getApps }, { getAuth, GoogleAuthProvider, signInWithPopup, signOut }] =
    await Promise.all([import('@firebase/app'), import('@firebase/auth')]);
  const app = getApps()[0] ?? initializeApp(config);
  const auth = getAuth(app);
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: 'select_account' });
  const result = await signInWithPopup(auth, provider);
  const token = await result.user.getIdToken();
  // Ledgerly issues its own session token; the Firebase session isn't needed after this.
  await signOut(auth);
  return token;
}

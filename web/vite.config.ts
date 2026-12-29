import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DEFAULT_DB_ID = 'ai-studio-android-jiggy-aec52404-4d50-4a7d-9de9-1262076266b6';

function readProjectFirebaseDefaults() {
  try {
    const gsPath = path.resolve(__dirname, '..', 'app', 'google-services.json');
    const fbJsonPath = path.resolve(__dirname, '..', 'firebase.json');
    if (!fs.existsSync(gsPath)) return null;

    const gs = JSON.parse(fs.readFileSync(gsPath, 'utf8'));
    const projectId = gs?.project_info?.project_id || '';
    const storageBucket = gs?.project_info?.storage_bucket || (projectId ? `${projectId}.firebasestorage.app` : '');
    const messagingSenderId = gs?.project_info?.project_number || '';
    const clients = Array.isArray(gs?.client) ? gs.client : [];
    const targetClient =
      clients.find((c: any) => c?.client_info?.android_client_info?.package_name === 'com.aistudio.jiggyboard.svsiwn') ||
      clients[0];
    const apiKey = targetClient?.api_key?.[0]?.current_key || '';
    if (!projectId || !apiKey) return null;

    let databaseId = DEFAULT_DB_ID;
    if (fs.existsSync(fbJsonPath)) {
      const fbJson = JSON.parse(fs.readFileSync(fbJsonPath, 'utf8'));
      const firstDb = Array.isArray(fbJson?.firestore) ? fbJson.firestore[0]?.database : fbJson?.firestore?.database;
      if (typeof firstDb === 'string' && firstDb.trim()) {
        databaseId = firstDb.trim();
      }
    }

    return {
      apiKey,
      authDomain: `${projectId}.firebaseapp.com`,
      projectId,
      storageBucket,
      messagingSenderId,
      appId: '',
      databaseId
    };
  } catch {
    return null;
  }
}

// Use VITE_BASE_PATH="/astachamma/" for 123pdfworld.com/astachamma,
// or "./" when packaging inside the Electron Windows .exe wrapper.
export default defineConfig({
  base: process.env.VITE_BASE_PATH || './',
  plugins: [react()],
  define: {
    __ASTA_FIREBASE_DEFAULTS__: JSON.stringify(readProjectFirebaseDefaults())
  },
  build: {
    outDir: 'dist',
    emptyOutDir: true
  },
  server: {
    port: 5173
  }
});

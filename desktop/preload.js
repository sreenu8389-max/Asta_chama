const { contextBridge } = require('electron');

function readArg(prefix, fallback) {
  const match = (process.argv || []).find((arg) => arg.startsWith(prefix));
  if (!match) return fallback;
  const val = match.slice(prefix.length).trim();
  return val || fallback;
}

contextBridge.exposeInMainWorld('astaDesktop', {
  platform: 'WINDOWS',
  deviceName: readArg('--asta-device=', 'Windows PC').slice(0, 60),
  appVersion: readArg('--asta-version=', '1.0.0').slice(0, 24)
});

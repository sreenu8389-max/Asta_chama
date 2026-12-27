const { contextBridge } = require('electron');
const os = require('node:os');

contextBridge.exposeInMainWorld('astaDesktop', {
  platform: 'WINDOWS',
  deviceName: `${os.hostname() || 'Windows PC'}`.slice(0, 60),
  appVersion: '1.0.0'
});

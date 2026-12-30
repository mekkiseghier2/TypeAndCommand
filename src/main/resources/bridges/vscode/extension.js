const fs = require('fs');
const net = require('net');
const os = require('os');
const path = require('path');
const vscode = require('vscode');

const APP_NAME = '{{APP_NAME}}';
const MAX_FRAME_LEN = 1000000;
const CONN_FILE = path.join(os.homedir(), '.typeandcommand', 'connection.txt');

let stopped = false;
let socket = null;
let reconnectTimer = null;

function readConnectionInfo() {
  try {
    if (!fs.existsSync(CONN_FILE)) return null;
    const lines = fs.readFileSync(CONN_FILE, 'utf8').split(/\r?\n/).map(s => s.trim());
    if (lines.length < 2 || !/^\d+$/.test(lines[0]) || !lines[1]) return null;
    return { port: parseInt(lines[0], 10), token: lines[1] };
  } catch {
    return null;
  }
}

function writeFrame(sock, text) {
  if (!sock || sock.destroyed) return;
  const payload = Buffer.from(String(text), 'utf8');
  const header = Buffer.alloc(4);
  header.writeUInt32BE(payload.length, 0);
  sock.write(Buffer.concat([header, payload]));
}

function scheduleReconnect(delayMs) {
  if (stopped || reconnectTimer) return;
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null;
    connect();
  }, delayMs);
}

function closeSocket() {
  if (socket) {
    const s = socket;
    socket = null;
    try {
      s.destroy();
    } catch {
      // ignore
    }
  }
}

async function handleRun(sock, cmdId, kind, command) {
  try {
    if (kind === '__list__') {
      const cmds = await vscode.commands.getCommands(true);
      const lines = cmds
        .filter(c => c && !c.startsWith('_'))
        .sort()
        .map(c => {
          const clean = c.replace(/[\t\r\n]/g, ' ');
          return `${clean}\t${clean}`;
        });
      writeFrame(sock, `RESULT\t${cmdId}\tOK\t${lines.join('\n')}`);
      return;
    }
    const target = (command || '').trim();
    if (!target) {
      writeFrame(sock, `RESULT\t${cmdId}\tERROR\tEmpty command`);
      return;
    }
    await vscode.commands.executeCommand(target);
    writeFrame(sock, `RESULT\t${cmdId}\tOK\tOK`);
  } catch (err) {
    const msg = err && err.message ? err.message : String(err);
    writeFrame(sock, `RESULT\t${cmdId}\tERROR\t${msg.replace(/[\r\n]/g, ' ')}`);
  }
}

function connect() {
  if (stopped) return;
  const info = readConnectionInfo();
  if (!info) {
    scheduleReconnect(2000);
    return;
  }

  let recvBuf = Buffer.alloc(0);
  let handshaked = false;
  const sock = new net.Socket();
  socket = sock;
  sock.setNoDelay(true);

  sock.on('connect', () => {
    const version = vscode.version || '1.0';
    writeFrame(sock, `HELLO\t${info.token}\t0\t${APP_NAME}\t${version}`);
  });

  sock.on('data', chunk => {
    recvBuf = Buffer.concat([recvBuf, chunk]);
    while (recvBuf.length >= 4) {
      const len = recvBuf.readUInt32BE(0);
      if (len < 0 || len > MAX_FRAME_LEN) {
        closeSocket();
        return;
      }
      if (recvBuf.length < 4 + len) return;
      const msg = recvBuf.slice(4, 4 + len).toString('utf8');
      recvBuf = recvBuf.slice(4 + len);

      if (msg === 'SHUTDOWN') {
        stopped = true;
        closeSocket();
        return;
      }
      if (!handshaked) {
        if (msg === 'OK') {
          handshaked = true;
          writeFrame(sock, 'KINDS\tcommand');
        } else {
          closeSocket();
          scheduleReconnect(3000);
        }
        continue;
      }
      const tab1 = msg.indexOf('\t');
      const tab2 = tab1 >= 0 ? msg.indexOf('\t', tab1 + 1) : -1;
      const tab3 = tab2 >= 0 ? msg.indexOf('\t', tab2 + 1) : -1;
      if (tab1 > 0 && tab2 > tab1 && tab3 > tab2) {
        const verb = msg.slice(0, tab1);
        if (verb === 'RUN') {
          const cmdId = msg.slice(tab1 + 1, tab2);
          const kind = msg.slice(tab2 + 1, tab3);
          const command = msg.slice(tab3 + 1);
          handleRun(sock, cmdId, kind, command);
        }
      }
    }
  });

  sock.on('error', () => {
    // reconnect handled on close
  });

  sock.on('close', () => {
    if (socket === sock) socket = null;
    if (!stopped) scheduleReconnect(2000);
  });

  sock.connect(info.port, '127.0.0.1');
}

function activate() {
  stopped = false;
  connect();
}

function deactivate() {
  stopped = true;
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  closeSocket();
}

module.exports = { activate, deactivate };

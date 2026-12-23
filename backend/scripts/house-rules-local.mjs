import {createServer} from 'node:http';
import worker from '../worker/house-rules/index.mjs';

createServer(async (req, res) => {
  try {
    const chunks = [];
    for await (const chunk of req) chunks.push(chunk);
    const request = new Request('http://127.0.0.1:8787' + req.url, {
      method: req.method, headers: req.headers, body: Buffer.concat(chunks)});
    const reply = await worker.fetch(request, {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'});
    res.writeHead(reply.status, {'Content-Type': 'application/json'});
    res.end(await reply.text());
  } catch {
    res.writeHead(400).end();
  }
}).listen(8787, '127.0.0.1');

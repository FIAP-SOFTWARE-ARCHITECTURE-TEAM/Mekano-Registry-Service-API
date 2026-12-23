// SOMENTE CI/local: substitui o login do Mekano-Serverless e a OS nos testes do Newman (RN-031).
// Responde que nao ha OS nao encerrada. Nao confere segredo nem token.
import { createServer } from 'node:http';

createServer((req, res) => {
  const responder = (status, corpo) => {
    res.writeHead(status, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(corpo));
  };
  const { pathname } = new URL(req.url, 'http://stub');
  if (req.method === 'POST' && pathname === '/auth/token/servico') {
    responder(200, { access_token: 'token-ci', token_type: 'Bearer', expires_in: 900 });
  } else if (req.method === 'GET' && pathname === '/api/v1/internal/os/nao-encerradas') {
    responder(200, { existe: false, total: 0 });
  } else {
    responder(404, { erro: 'rota inexistente' });
  }
}).listen(9000);

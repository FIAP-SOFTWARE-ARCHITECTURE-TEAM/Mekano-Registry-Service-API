// Gera um par de chaves Ed25519 efêmero e um JWT EdDSA de teste (iss/aud mekano-api, 15 min), para rodar o
// Registry localmente ou no CI com autenticação ligada (RN-046). Nada é gravado em disco nem versionado.
//
// Uso:  node scripts/gerar-jwt-teste.mjs [perfil1,perfil2,...]
// Saída (linhas CHAVE=VALOR, aptas para $GITHUB_ENV ou "export"):
//   REGISTRY_JWT_PUBLIC_KEY=<Base64 do DER SPKI>  -> variável do serviço (docker compose)
//   JWT_TESTE=<jwt>                               -> --env-var token=... do Newman (equipe)
//   JWT_SERVICO=<jwt>                             -> --env-var serviceToken=... (service:supplies-purchase)
//   JWT_AUTH=<jwt>                                -> --env-var authToken=... (service:auth, rotas internas de login)
import { generateKeyPairSync, randomUUID, sign } from 'node:crypto';

const perfis = (process.argv[2] ?? 'administrador').split(',').map((p) => p.trim()).filter(Boolean);
const { publicKey, privateKey } = generateKeyPairSync('ed25519');
const agora = Math.floor(Date.now() / 1000);
const b64url = (valor) => Buffer.from(valor).toString('base64url');
const cabecalho = b64url(JSON.stringify({ alg: 'EdDSA', typ: 'JWT', kid: 'mekano-ed25519-01' }));
const payload = b64url(JSON.stringify({
  iss: 'mekano-api', aud: 'mekano-api', sub: randomUUID(), name: 'Teste', groups: perfis,
  jti: randomUUID(), iat: agora, nbf: agora, exp: agora + 900,
}));
const assinar = (corpo) => sign(null, Buffer.from(`${cabecalho}.${corpo}`), privateKey).toString('base64url');
// Token de serviço do Supplies, único perfil aceito pelo batch interno de peças
const payloadServico = b64url(JSON.stringify({
  iss: 'mekano-api', aud: 'mekano-api', sub: 'supplies-purchase', name: 'Teste', groups: ['service:supplies-purchase'],
  jti: randomUUID(), iat: agora, nbf: agora, exp: agora + 900,
}));

const payloadAuth = b64url(JSON.stringify({
  iss: 'mekano-api', aud: 'mekano-api', sub: 'service:auth', groups: ['service:auth'],
  jti: randomUUID(), iat: agora, nbf: agora, exp: agora + 900,
}));

console.log(`REGISTRY_JWT_PUBLIC_KEY=${publicKey.export({ type: 'spki', format: 'der' }).toString('base64')}`);
console.log(`JWT_TESTE=${cabecalho}.${payload}.${assinar(payload)}`);
console.log(`JWT_SERVICO=${cabecalho}.${payloadServico}.${assinar(payloadServico)}`);
console.log(`JWT_AUTH=${cabecalho}.${payloadAuth}.${assinar(payloadAuth)}`);

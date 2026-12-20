---
name: security-review
description: Revisar a segurança de aplicações Spring Boot com OAuth2, OIDC e JWT, incluindo autorização, exposição de endpoints e tratamento de credenciais. Use para auditoria ou mudança de fluxos de segurança.
---

# Revisão de segurança

Mapeie os fluxos completos de autenticação: origem da identidade, vinculação à conta local, emissão e persistência de tokens, validação na API e autorização no método de serviço. Leia a configuração de todas as `SecurityFilterChain` na ordem efetiva e confira os matchers, exceções e endpoints não cobertos por cada cadeia.

Verifique clientes OAuth2, tipos de concessão, PKCE, URIs de redirecionamento, consentimento, expiração e rotação de refresh tokens conforme o contrato do projeto. Confira assinatura, chave pública, emissor, validade, audiência quando exigida, escopos e conversão de papéis do JWT. Distinga autenticação da autorização por escopo, papel e identidade do recurso.

Revise login local e OIDC quanto a estado da conta, vínculo de identidade externa, e-mail verificado, sessão, CSRF e tratamento de erros. Examine exposição de API, documentação, Actuator e endpoints OAuth2. Avalie armazenamento, injeção e rotação de credenciais, permissões de arquivos e risco de registrar segredos. Não leia nem reproduza valores reais de credenciais, tokens ou chaves.

Para cada achado, cite o caminho de código e descreva condição, efeito e evidência. Diferencie fato observado, hipótese e regra de negócio pendente de decisão. Priorize um teste reproduzível que comprove o risco antes de sugerir uma correção; não desative controles para facilitar a revisão.

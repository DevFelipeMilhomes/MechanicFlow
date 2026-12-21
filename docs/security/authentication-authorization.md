# Autenticação e autorização do backend

Estado observado no código em 20/12/2026. Esta página descreve comportamento existente, não uma promessa de configuração de produção.

## Acesso à API

As rotas `/api/**` usam JWT e sessão stateless. O filtro exige `SCOPE_mechanicflow.api`; os services exigem papéis com `@PreAuthorize`. Assim, escopo e papel são necessários para cada operação protegida. Alterações de OS também comparam `professional_id` do token ao profissional responsável. A consulta de OS por ID aceita GERENTE, MECANICO e RECEPCIONISTA. A busca paginada de OS usa os mesmos papéis, com filtros por status, veículo e profissional; atualmente esses filtros não restringem a consulta ao próprio mecânico.

O JWT de acesso emitido pelo servidor local carrega `sub`/`app_user_id`, `professional_id` e `roles`. O conversor transforma papéis em autoridades `ROLE_*` e preserva escopos `SCOPE_*`. O decoder valida a assinatura e o emissor configurado. Decisões de acesso baseadas em identidade de recurso devem permanecer no servidor; um ID enviado no corpo da requisição não comprova autorização.

## Entrada de usuários

O backend possui autenticação local com senha armazenada via BCrypt e login OIDC Google. O primeiro vínculo Google exige e-mail verificado correspondente a uma conta local já cadastrada; o sistema usa o identificador Google nas entradas seguintes. Contas desabilitadas e usuários sem papéis não entram pelo fluxo Google. A criação de conta local é restrita ao gerente. Há bootstrap administrativo opcional para a instalação inicial.

O Authorization Server persiste clientes, autorizações e consentimentos no PostgreSQL. O cliente Postman semeado usa authorization code, PKCE, refresh token rotativo, acesso de 10 minutos e refresh de 7 dias. O cliente Swagger é público, usa authorization code e PKCE e tem redirecionamento localhost. Esses tempos e redirecionamentos são propriedades dos clientes semeados; configurações persistidas anteriormente precisam ser verificadas separadamente.

## Cadeias e superfície exposta

`SecurityConfig` aplica cadeias nesta ordem: Actuator, Authorization Server, API e web. A cadeia da API desabilita CSRF por ser stateless. Os fluxos web usam sessão, form login/HTTP Basic e login OIDC. O logout de sessão não equivale, por si só, à revogação imediata de um JWT já emitido.

Swagger/OpenAPI são acessíveis sem autenticação de página, mas chamadas à API continuam exigindo token. A cadeia do Actuator permite `health`, `metrics` e `prometheus`; a exposição efetiva depende também da configuração e da rede. O servidor de gerenciamento está configurado na porta 8081.

## Decisões ainda necessárias

Definir prazo de inatividade da sessão web, política de revogação após desligamento ou troca de papel, limpeza de autorizações e consentimentos, exigência de audiência para JWT e publicação de Swagger/metrics em produção. Essas decisões devem ser verificadas em testes de integração de segurança e refletidas na implantação. Os segredos e chaves são fornecidos por configuração externa; não devem entrar nesta documentação.

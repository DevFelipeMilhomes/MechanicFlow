# Plano de adequação do backend às regras de negócio

Data: 20/12/2026. Status: execução iniciada; consultar o estado do código e os testes para confirmar cada entrega.

## Progresso da execução

- E1: endpoint de exclusão operacional de OS removido.
- E2: novos registros de OS recebem snapshots de nome do cliente, placa/modelo/proprietário do veículo e nome do profissional; registros anteriores indicam ausência de snapshot. CPF/telefone e nomes dos itens ainda dependem do cadastro atual, e o proprietário ainda não tem identidade estruturada.
- E3: cancelamento libera reservas não usadas na mesma transação; atualização administrativa de estoque usa lock e rejeita troca de peça e alteração direta das reservas. Ainda faltam comandos explícitos de entrada/saída, motivo e ator.
- E6: transições restringidas a `OPEN → IN_PROGRESS/CANCELLED` e `IN_PROGRESS → COMPLETED/CANCELLED`; execução e conclusão por serviço ainda pendentes.
- E9: listagem paginada de OS com filtros por status, veículo e profissional. Inativação de catálogos, vínculo cliente–veículo e busca mais ampla ainda pendentes.
- E10: comportamento atual de autenticação e autorização documentado em `docs/security/authentication-authorization.md`; decisões de revogação, sessão e produção ainda pendentes.
- Decisões do estudo: serviços adicionais podem ser propostos na mesma OS ativa e exigem decisão individual; pedidos de privacidade são avaliados manualmente, sem prazo universal ou descarte automático. RN/RF/RNF, modelo de domínio e ADRs foram atualizados.
- E4/E6, execução parcial: `service_order_service_item` registra proposta, autorização/recusa, referência da decisão, profissional registrador e execução. O backend impede iniciar OS com propostas sem nenhuma autorização e concluir com proposta pendente ou serviço autorizado não executado. Ainda faltam evidência forte da manifestação do cliente, orçamento versionado, vínculo entre peça e serviço e fluxo de diagnóstico.
- E8, execução parcial: API registra pedidos de acesso, correção e exclusão e decisão manual do gerente com justificativa. `APPROVED` não executa descarte; comando separado exclui cliente ou veículo sem OS relacionada e marca `COMPLETED`. Exclusão direta foi bloqueada. Não existe rotina automática. Casos com histórico, profissionais, exportação e correção efetiva ainda são pendentes.
- Contratos dos fluxos implementados e suas limitações estão em `docs/api/service-orders-and-privacy.md`.
- As demais entregas continuam pendentes. Esta seção registra somente o trabalho implementado, não homologação.

## Escopo e método

Foram analisados os cinco documentos Markdown existentes em `docs` (domínio, arquitetura, requisitos funcionais, não funcionais e regras de negócio) e os seis diagramas PNG (C1, C2, C3, modelos de banco e casos de uso). O confronto utiliza services, controllers, DTOs, validators, mappers, configuração de autenticação e esquema SQL do backend. Os caminhos de código abaixo são relativos a `backend/src/main/java/com/devfelipemilhomes`; migrations são relativas a `backend/src/main/resources/db/migration`.

“Implementada” significa evidência na análise estática, não homologação por execução. Não foram executados build, testes ou operações em banco. Infraestrutura implantada, medidas organizacionais e políticas externas ao repositório não foram verificadas. Brasil é a jurisdição considerada, coerente com CPF e idioma; prazos fiscais específicos dependem da operação e devem ser confirmados antes de parametrizar a retenção.

## Resultado principal

A base de cadastros, permissões e reservas existe. As maiores lacunas são diagnóstico estruturado, autorização do cliente, execução por serviço, histórico independente dos cadastros, transferência de atendimento e política de retenção. Há divergências de comportamento que exigem correção, não apenas documentação: exclusão direta de OS, alteração de itens após criação, transições permissivas e cancelamento sem liberação automática.

## 1. Rastreabilidade das 84 regras de negócio

| Regras | Situação atual e evidência | Ação planejada |
|---|---|---|
| RN-001 | Parcial: `Vehicle.proprietor` é texto; não há vínculo proprietário–cliente para listar veículos de um cliente. | Modelar proprietário identificável, separado do solicitante da OS; definir se todo proprietário precisa ser cliente. |
| RN-002–003 | Parcial: proprietário textual obrigatório; `ServiceOrder` associa cliente e veículo independentemente. | Preservar essa independência, acrescentando referência estável do proprietário. |
| RN-004–005 | Implementadas na entrada: DTOs validam obrigatórios; CPF/telefone e placa têm validação. | Manter contratos e restrições de persistência compatíveis. |
| RN-006 | Parcial: registra proprietário atual em texto, sem identidade estruturada. | Registrar identidade e origem da informação sem coletar dados desnecessários. |
| RN-007–008 | Parcial/divergente: `VehicleService.update` altera proprietário; OS não tem snapshot dele. | Snapshot do proprietário na criação da OS; alteração cadastral não altera histórico. |
| RN-009 | Parcial: múltiplas funções por profissional; `disassociateRole` pode remover a última. | Garantir ao menos uma função e decidir explicitamente sobre múltiplas funções e funções customizadas. |
| RN-010–011 | Implementadas por `@PreAuthorize` nos cadastros. | Documentar matriz completa de papéis e escopos. |
| RN-012 | Parcial: criação usa profissional do JWT e edição valida responsável; consulta é por ID e aceita três papéis. | Listagem de próprias OS; explicitar alcance de consulta de terceiros. |
| RN-013 | Implementada no fluxo exposto: responsável vem da identidade e não há troca pelo DTO de atualização. | Preservar; transferência deve ser outro comando. |
| RN-014 | Ausente como fluxo coordenado. | Nova OS vinculada, autorização e cancelamento transacional da anterior. |
| RN-015–017 | Implementadas quanto a papéis de administração. Retenção/exclusão ainda não atende ao domínio. | Manter autorização e substituir exclusões pelos fluxos adequados. |
| RN-018–020 | Implementadas: associações e estado inicial `OPEN`; responsável obrigatório desde criação. | Documentar que existe um único responsável por OS, atendendo ao mínimo de um. |
| RN-021–022 | Parcial: quatro estados; `validateModifyStatus` bloqueia terminais, mas permite `IN_PROGRESS → OPEN` e `OPEN → COMPLETED`. | Tabela explícita de transições e pré-condições. |
| RN-023–025 | Divergentes: `addServiceItem`, `removeServiceItem`, `addPart` e reserva adicional operam em OS aberta/em andamento. | Resolver semântica de imutabilidade; proposta na seção 2. |
| RN-026 | Parcial: conclusão exige ausência de reservas pendentes; não verifica execução de serviços/autorização. | Validar conclusão por item e autorização. |
| RN-027–028 | Implementadas: concluída não reabre. | Preservar e testar matriz inteira. |
| RN-029–030 | Parcial: cancelamento existe e terminal não retorna, mas falta coordenação das reservas. | Cancelamento atômico e idempotente. |
| RN-031 | Divergente: `ServiceOrderService.delete` permite exclusão por gerente; FKs podem impedir alguns casos, não todos. | Retirar exclusão operacional; descarte somente via retenção. |
| RN-032–036 | Ausentes como processo: há texto `diagnosis` na criação, mas não tipo, procedimentos, resultado posterior e vínculo com execução. | Módulo de diagnóstico e derivação de OS. |
| RN-037–038 | Ausentes: sem isenção e sem fluxo de recusa total. | Registro operacional de isenção e encerramento sem OS de execução na recusa total. |
| RN-039–045 | Ausentes: sem decisão por item, evidência de autorização ou bloqueio por falta de autorização. | Orçamento/proposta e autorização versionada; bloquear execução não autorizada. |
| RN-046 | Parcial: associação de catálogo não distingue serviço previsto de executado. | Estado, profissional, observações e datas por item. |
| RN-047–048 | Implementadas para peças: `quantityUsed` e consumo ligado à OS. | Integrar com autorização e estado de execução. |
| RN-049–051 | Ausentes como fluxo: criar outra OS manualmente não registra comunicação, decisão ou vínculo causal. | Ocorrência adicional, ciência do cliente e OS derivada autorizada. |
| RN-052–058 | Implementadas no fluxo de reserva/consumo/liberação, com validações, locks e checks SQL. | Preservar invariantes também nas operações administrativas. |
| RN-059–060 | Parciais: estoque pode ser criado/ajustado; não há comandos claros de entrada e saída incremental administrativa. | Comandos por quantidade, motivo, ator e movimento, em transação. |
| RN-061–062 | Implementadas: disponível = físico − reservado; consumo reduz físico e reservado. | Documentar significado de cada contador. |
| RN-063 | Divergente: cancelamento lança erro enquanto houver reserva não consumida. | Liberar automaticamente somente saldo não usado. |
| RN-064 | Implementada no fluxo de liberação: quantidade usada não retorna. | Preservar na automação de cancelamento. |
| RN-065–066 | Implementadas: estado/data/motivo; `ServiceOrderUpdateDTO` exige motivo não vazio em cancelamento. | Acrescentar evento com ator; preservar validação. |
| RN-067 | Divergente, mesma lacuna da RN-063. | Cancelamento e liberação na mesma transação. |
| RN-068 | Parcial: não existe marcação de execução por serviço. | Preservar execução anterior ao cancelamento. |
| RN-069–071 | Parciais: terminal continua no banco normalmente, mas DELETE pode remover e faltam consultas históricas. | Proibir DELETE operacional e implementar histórico paginado. |
| RN-072–074 | Ausentes: `ServiceOrderMapper.toResponse` lê dados atuais de cliente/veículo/profissional e nomes atuais de itens. | Snapshots mínimos; histórico de proprietário. Preços já são copiados nas associações. |
| RN-075–078 | Ausentes como política temporal: deletes diretos; FKs `RESTRICT` bloqueiam enquanto houver referência, independentemente da idade. | Substituir regra genérica de cinco anos por política fundamentada, sem apenas acrescentar comparação de datas. |
| RN-079 | Implementada quanto ao papel GERENTE. | Separar execução administrativa de pedido de direitos pelo titular. |
| RN-080 | Parcial: FKs preservam integridade, mas não permitem ciclo completo de descarte com histórico necessário. | Separar dados identificáveis de histórico técnico e executar descarte controlado. |
| RN-081 | Parcial/ambígua: gerente administra cadastros, não ganha automaticamente papel de mecânico. | Enumerar operações administrativas de OS; não presumir acesso irrestrito. |
| RN-082–083 | Implementadas nas alterações de OS: papel MECANICO e comparação de `professional_id`. | Preservar em todos os comandos novos. |
| RN-084 | Ausente como fluxo, mesma lacuna da RN-014. | Transferência autorizada com vínculo e cancelamento coordenados. |

## 2. Contradições documentais a resolver antes dos contratos novos

1. **Imutabilidade versus evolução do atendimento:** decisão tomada: dados iniciais ficam preservados; serviços adicionais podem ser propostos na mesma ordem ativa e exigem decisão própria do cliente. RN-023–025, RN-043/045/051, RF-009/011/013 e RNF-006 foram alinhados. Ainda falta trilha completa para observações e correções.
2. **Diagnóstico e ordem derivada:** RN-036 e RF-010.9 pressupõem nova OS para concluir diagnóstico; RN-038 permite recusa sem nova OS. Proposta: resultado → proposta → decisão; autorização gera execução e encerra diagnóstico; recusa total encerra diagnóstico sem execução. Definir momento exato da conclusão e tratamento de decisão pendente.
3. **Estado de diagnóstico:** RF-010.2 menciona estado não listado em RN-021. Proposta: tipo `DIAGNOSIS` separado do estado operacional; usar `IN_PROGRESS` para diagnóstico em curso, atualizando o texto do RF.
4. **Cobrança fora do escopo:** RN-037 exige isenção apesar da exclusão de módulo financeiro. Registrar valor previsto e motivo de isenção como dado operacional; não implementar pagamentos ou cobrança.
5. **Cliente e proprietário:** `model.md` sugere que o cliente da OS é proprietário; RN-002/003 permite pessoas diferentes. Alinhar texto, cardinalidades e diagramas ao segundo caso.
6. **Versão:** `functional.md` tem cabeçalho v1.0 e escopo v1.1. Uniformizar versão e registrar alterações.
7. **Integrações externas:** RF exclui terceiros, mas existe login Google. Esclarecer que integração de identidade já faz parte da solução; WhatsApp e integrações operacionais continuam fora do escopo.
8. **Consulta e administração de OS:** RN-012 não estabelece expressamente proibição de consultar terceiros. O backend permite consulta a gerente, recepcionista e mecânico. Definir matriz por finalidade; não classificar essa consulta automaticamente como violação.

## 3. Retenção, exclusão e legislação brasileira

### Avaliação

RN-076–078 e RF-020 tratam cinco anos desde a última OS como impedimento absoluto à exclusão de todo cadastro. Isso não equivale a uma obrigação geral da LGPD. Retenção precisa de finalidade, necessidade e fundamento; direitos de correção e de tratamento de dados excessivos não podem ser recusados só por esse prazo. Imutabilidade não autoriza conservar todos os identificadores indefinidamente. A LGPD também admite hipóteses de conservação: exclusão não é incondicional. Referência: [LGPD, arts. 6, 7, 15, 16 e 18](https://planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709compilado.htm).

O prazo de cinco anos do art. 27 do CDC é prescricional e possui marco próprio; não determina conservar todo cadastro por cinco anos desde a última OS. Além disso, serviços precisam de orçamento e autorização conforme os arts. 39, VI, e 40, observadas suas disposições. Propor autorização também para serviços diretos e diagnóstico cobrado, não apenas os decorrentes de diagnóstico. [Código de Defesa do Consumidor](https://www.planalto.gov.br/ccivil_03/leis/l8078compilado.htm).

Trata-se de risco de inadequação da redação e do desenho, não conclusão sobre infração concreta da oficina. A tabela de prazos por documento deve ser validada com responsáveis jurídico/contábil considerando obrigações efetivamente aplicáveis.

### Redação substitutiva proposta

- **RN-075:** cada categoria de dado terá finalidade, fundamento, prazo ou critério de término, marco inicial, responsável e procedimento de descarte definidos em política versionada.
- **RN-076:** cinco anos não será prazo universal; obrigações específicas e necessidade demonstrada determinarão retenção por categoria/documento.
- **RN-077/078:** pedido será avaliado por dado e finalidade; conservação parcial terá justificativa registrada e acesso restrito. Novo atendimento não reinicia indiscriminadamente o prazo de todos os documentos antigos.
- **RN-079:** operação administrativa continua restrita a profissional autorizado; o titular poderá solicitar exercício de direitos por canal próprio, sem precisar de conta de gerente.
- **RN-080:** histórico necessário terá identificação mínima; término da finalidade resultará em descarte ou anonimização efetiva, ressalvadas hipóteses justificadas de conservação. Inativação lógica não será tratada como eliminação.
- **RN-031/069/070/071:** permanência do histórico fica sujeita à política de retenção; preservar fatos operacionais não significa manter identificação pessoal eternamente.
- **RN-024/072:** permitir retificação controlada de dado inexato e tratamento de privacidade sem reescrever silenciosamente fatos do atendimento.

### Implementação proposta

Criar `privacy` com pedidos, decisão fundamentada, eventos e execução de descarte. Criar política por categoria e bloqueio de descarte por obrigação/litígio com revisão e término. Incluir titulares que sejam clientes, proprietários ou profissionais; conta de acesso é outro conjunto de dados. Usar verificação proporcional de identidade e exportação com acesso restrito. Não criar consentimento genérico obrigatório para todo tratamento.

Inventariar CPF, telefone, e-mail, placa vinculável, proprietário textual, snapshots, textos livres, trilhas e autorizações OAuth2. Reduzir DTOs: resumo de OS atualmente inclui CPF e telefone do profissional; justificar necessidade ou retirar. Definir campos necessários por operação antes de copiar snapshots.

Prever processamento em lotes idempotentes, simulação, trilha mínima sem duplicar os dados apagados, invalidação de caches e procedimento de expiração/restauração de backups. Após restauração, reaplicar descartes já autorizados antes de liberar acesso. Revisar FKs e nulabilidade em novas migrations; não remover integridade indiscriminadamente nem apagar OS para conseguir apagar cliente. Pseudonimização com vínculo recuperável continua exigindo proteção.

Critérios de aceite: cadastro sem OS; titular proprietário diferente do solicitante; documento antigo e atendimento recente; conservação parcial fundamentada; pedido de correção; suspensão por litígio; descarte de snapshots/textos livres; repetição segura; restauração de backup; ausência de exposição de terceiros na exportação. RF-020 e RNF-020 devem referenciar a mesma política.

## 4. Plano de implementação por entrega

Prioridades: P0 = integridade/conformidade essenciais; P1 = completar atendimento; P2 = operação e escala. Esforço relativo: S pequeno, M médio, L grande. As entregas incluem DTOs, migrations novas, documentação OpenAPI e testes pertinentes.

| Entrega | Prioridade / esforço | Dependências | Trabalho e critério de aceite |
|---|---|---|---|
| E0 — Contrato de domínio | P0 / M | Nenhuma | Resolver seção 2, matriz de acesso e política de dados. Publicar ADRs e atualizar RN/RF antes de fixar contratos. |
| E1 — Proteção imediata do histórico | P0 / S | E0 | Remover/rejeitar DELETE operacional de OS inclusive sem itens; impedir exclusão indireta. Testar gerente, terminais e rollback. Não substituir por retenção eterna. |
| E2 — Histórico e proprietário | P0 / L | E0 | Identidade do proprietário, snapshots mínimos, nomes/preços de itens históricos e consultas independentes do cadastro atual. Editar cliente/veículo/catálogo não muda OS existente. |
| E3 — Estoque administrativo e cancelamento | P0 / L | E0 | Transações e locks em todos os escritores; entrada/saída/ajuste por delta com motivo e ator; não aceitar alteração arbitrária de reservas ou troca da peça do estoque com histórico. Cancelar libera saldo não usado uma vez. |
| E4 — Proposta e autorização | P0 / L | E0, E2 | Decisão por serviço na mesma ordem ativa, incluindo novos serviços. Concluir orçamento/evidência versionados, identidade de quem autoriza e vínculo peça–serviço. Sem autorização, execução do serviço é bloqueada. |
| E5 — Diagnóstico | P1 / L | E4 | Tipo, procedimentos, observações, resultado, proposta vinculada, isenção operacional e encerramento por autorização/recusa. Resultado precede ordem derivada. |
| E6 — Execução e estados | P1 / M | E3, E4 | Máquina de estados explícita; execução/conclusão por item; observações como eventos. Concluir somente com serviços cumpridos e reservas resolvidas; terminais sem reabertura. |
| E7 — Problemas adicionais e transferência | P1 / L | E3–E6 | Vínculos entre ordens, autorização e comunicação registrada. Nova OS/cancelamento da anterior em transação, evitando duplicação em repetição. Mecânico não assume diretamente OS alheia. |
| E8 — Retenção e direitos | P0 / L | E0, E2 | Registrar e analisar pedidos manualmente. `APPROVED` não significa eliminação realizada. Implementar correção, exportação e descarte controlado quando houver política por categoria; manter eliminação automática desativada. |
| E9 — Cadastros e consultas | P1 / M | E0, E2 | Inativar peça/serviço preservando histórico; impedir novo uso de inativo. Garantir função obrigatória. Histórico e busca paginados por cliente/veículo/responsável/status/período; estoque zero/baixo com mínimo configurável. |
| E10 — Identidade e documentação | P1 / M | E0 | Documentar seção 6; definir desligamento, revogação, sessão inativa e mudanças de papel; implementar lacunas acordadas sem enfraquecer filtros existentes. |
| E11 — Operação e homologação | P2 / M | Entregas anteriores | Carga representativa, backup/restauração, métricas, configurações de implantação e testes completos dos novos fluxos. |

E8 tem prioridade alta apesar de depender do modelo histórico. Política e minimização começam em E0; execução segura do descarte vem após E2. E3 deve preceder novos fluxos que gerem reservas em múltiplas ordens.

### Detalhes técnicos críticos

- `StockService.create/update` gravam estoque e movimentos sem transação de service, ao contrário de reserva/consumo/liberação. `update` usa DTO com saldo absoluto e reserva, sem lock equivalente ao fluxo de OS. Corrigir o conjunto, não apenas acrescentar liberação no cancelamento.
- Ordenar locks de múltiplas peças de modo consistente; testar cancelamento concorrente com consumo e ajuste concorrente com reserva. Uma falha deve desfazer OS, saldo e movimento juntos.
- `releaseToStock` remove associação totalmente liberada sem consumo; V10 permite preservar movimentos com referência nula. Registrar identificação estável da OS no evento para não perder rastreabilidade quando a associação desaparece.
- Serviços associados precisam distinguir escopo autorizado de fatos executados. Remover item já executado não será alternativa válida de correção; usar evento corretivo fundamentado.
- Novos comandos devem aplicar papel, escopo e identidade do recurso no servidor. Não inferir autorização de um ID fornecido pelo cliente HTTP.
- Não preencher snapshots antigos com dados atuais fingindo que eram históricos. Marcar procedência e limitação; usar informação histórica verificável quando disponível. Não atribuir autorizações retroativas fictícias a OS legadas.
- Migrar por expansão, preenchimento verificável e posterior restrição. Manter leitura compatível durante transição e reconciliar saldos antes de ativar comandos novos. Não editar V1–V10 já aplicadas.

## 5. Cobertura dos requisitos funcionais e não funcionais

| Requisitos | Avaliação e destino |
|---|---|
| RF-001–003 | CRUD/busca presentes; faltam associação cliente–veículos, histórico, retenção e proteção da última função. E2/E8/E9. |
| RF-004–005 | CRUD presente; exclusão física não implementa inativação. E9. |
| RF-006 | Reservar/consumir/liberar presentes; mínimos de estoque, entradas incrementais e cancelamento automático faltam ou são parciais. E3/E9. |
| RF-007 | Criação básica presente; escopo e captura histórica incompletos. E2/E4. |
| RF-008 | Consulta por ID presente; filtros e listagem de OS ausentes no controller. E9. |
| RF-009 | Imutabilidade parcial e contraditória. E0/E1/E2/E4. |
| RF-010–011 | Diagnóstico e autorização estruturados ausentes. E4/E5. |
| RF-012 | Peças consumidas presentes; execução/conclusão por serviço e observações faltam. E6. |
| RF-013–014 | Responsável protegido; novos problemas e transferência coordenada ausentes. E7. |
| RF-015–017 | Estados e motivo existem; faltam matriz estrita, conclusão por serviço e liberação no cancelamento. E3/E6. |
| RF-018–020 | Histórico, permissões detalhadas e retenção precisam completar-se. E2/E8/E9/E10. |
| RNF-001–003 | Autenticação/papéis/hash presentes. Sessão inativa, logout versus tokens e TLS da implantação precisam contrato/verificação. E10/E11. |
| RNF-004–005, RNF-008 | FKs/checks/locks presentes; transações administrativas e concorrência entre todos os escritores incompletas. E3. |
| RNF-006 | Sem snapshots completos, não atende preservação indireta. E2. |
| RNF-007 | Meta de 2 s não comprovada. Definir carga, volume, percentil e ambiente; medir consultas e gravações. E11. |
| RNF-009–010 | Disponibilidade/backup não são comprováveis por código de domínio. Definir RPO/RTO, retenção de backups e teste de restauração. E11. |
| RNF-011 | Movimentos e datas existem; faltam ator por movimento e eventos de transição de OS. E3/E6. |
| RNF-012–013 | Predominantemente frontend, fora desta implementação; backend deve fornecer erros estáveis e aplicar regras independentemente da UI. |
| RNF-014–015 | Camadas e suíte de testes existem; novos fluxos precisam cobertura. Sem alegar testes aprovados nesta análise. |
| RNF-016 | Arquitetura/diagramas omitem identidade, políticas e processos novos. E0/E10 e atualização em cada entrega. |
| RNF-017 | Navegadores dependem da homologação frontend, fora do backend. |
| RNF-018 | Documentar configuração e perfis sem segredos; verificar ambiente real. E10/E11. |
| RNF-019 | Buscas atuais retornam listas sem paginação; planejar índices, paginação e acesso histórico. E9/E11. |
| RNF-020 | Acesso por papel presente; minimização e retenção insuficientes. E2/E8/E10. |
| RNF-021 | Manter organização por domínio e introduzir comandos/estados controlados. Não acrescentar pagamentos/WhatsApp neste plano. |

## 6. Comportamentos existentes a documentar

Criar `docs/security/authentication-authorization.md` e `docs/api/backend-contracts.md`, além de atualizar RNF-001/002/003 e arquitetura. Distinguir estado atual de comportamento aprovado.

| Comportamento encontrado | Evidência / conteúdo documental |
|---|---|
| OAuth2 Authorization Server + Resource Server + login OIDC Google | `SecurityConfig`, `AuthorizationServerConfig`, `CustomOidcUserService`. Diagrama de fluxos e fronteiras de confiança; Google como provedor externo. |
| API exige escopo além do papel | `/api/**` exige `SCOPE_mechanicflow.api`; services aplicam `@PreAuthorize`; alteração de OS exige responsável. Documentar interseção dos controles. |
| JWT carrega identidade local | `sub`, `app_user_id`, `professional_id`, `roles`; converter preserva scopes e transforma papéis em authorities. Emissor e validade validados pelo decoder. |
| Senhas locais com BCrypt | `SecurityConfig.passwordEncoder`, `UserService.create`; criação/consulta de contas restritas ao gerente. Conta e profissional são entidades distintas. |
| Vínculo Google com cadastro existente | `AppUserIdentityService`: primeiro vínculo por e-mail verificado e normalizado; `googleSub` estável, conta habilitada e funções; sem cadastro público automático. |
| Clientes OAuth2 distintos | Postman: authorization code + PKCE, refresh token rotativo, acesso 10 minutos e refresh 7 dias no seed. Swagger: cliente público com PKCE e redirect localhost. Não generalizar esses tempos ao Swagger ou a clientes já persistidos. |
| Persistência OAuth2 | Migrations V7–V9 e `AuthorizationServerPersistenceConfig`: clientes, autorizações e consentimentos no banco; documentar ciclo de limpeza e retenção. |
| Sessão e CSRF por cadeia | API stateless com CSRF desabilitado; outras cadeias têm fluxos web, form login/HTTP Basic/OIDC. Documentar logout de sessão separadamente de revogação de tokens. |
| Superfície pública | Swagger/OpenAPI e matchers de health/prometheus/metrics permitem acesso sem autenticação; exposição efetiva também depende de configuração/rede. Decidir política de produção e acesso de monitoramento. |
| Bootstrap administrativo | Classes em `security/adminBootstrap` e métodos de criação de profissional/conta. Documentar instalação inicial e parâmetros sem valores sensíveis. |
| Funções múltiplas e gerenciamento de roles | `ProfessionalService.assignRole/disassociateRole` e domínio `role`; esclarecer se papel cadastrado sem uso em expressão concede alguma operação — não presumir que concede. |
| Validação e unicidade | Normalização CPF/placa/username/e-mail, validadores e constraints de unicidade. Registrar formatos, erros e campos opcionais. |
| Estoque | Contadores físico/reservado/usado, preço copiado na associação e nome/preço no movimento; efeitos de liberar totalmente item sem uso. |
| Consultas | Consultas por exemplo e permissões dos catálogos, consulta de OS por três papéis, histórico de movimentos por gerente/mecânico. Publicar matriz real. |

Pendências de segurança para E10: definir latência máxima para revogar acesso após desligamento/troca de papel; avaliar revalidação do estado local no refresh; configurar inatividade de sessão; contrato de audiência/claims obrigatórias; política de clientes/redirects por ambiente; recuperação de acesso e proteção contra tentativas repetidas. São propostas a especificar/verificar, não funcionalidades dadas como existentes. Preservar bibliotecas e validação de tokens estabelecidas.

## 7. Atualização de cada documento e diagrama

- `requirements/business-rules.md`: ajustes da seção 2, substituição RN-075–080 e novas regras de autorização, execução por item, auditoria e privacidade.
- `requirements/functional.md`: versão uniforme; APIs de consulta, inativação, diagnóstico, decisões e direitos; critérios de conclusão e exceção de recusa total.
- `requirements/non-functional.md`: política de sessão/tokens, retenção fundamentada, trilha de ator, metas mensuráveis e escopo frontend/infraestrutura.
- `domain/model.md`: separar proprietário, solicitante, proposta, autorização, OS e eventos; explicar isenção sem módulo financeiro.
- `architecture/architecture.md`: manter camadas; novos ADRs para snapshots, eventos, transações, autorização e retenção. Detalhar JPA para domínio e JDBC para persistência OAuth2.
- C1/C2/C3: incluir provedor Google, componentes de identidade, autorização e tarefas de retenção; mostrar fronteira administrativa/observabilidade e localização da terminação TLS a confirmar na implantação.
- Modelo comprimido: alinhar nomes `service_item`, `service_order_service_item`, `stock_moviment` ao banco; incluir entidades de conta e OAuth2. Modelo expandido também omite essas entidades e os campos históricos de movimento posteriores.
- Ambos os modelos: adicionar proprietário estruturado, snapshots, eventos, diagnóstico/autorização e privacidade conforme migrations aprovadas; representar FK opcional do movimento após V10.
- Casos de uso: acrescentar diagnóstico, autorizar/recusar, execução por item, transferência, consulta histórica, autenticação e direitos de titulares. Manter autorização do cliente distinta do usuário interno que a registra.

## 8. Validação e conclusão de cada entrega

Usar os testes existentes como regressão, especialmente `ServiceOrderFlowIT`, `ServiceOrderSecurityIT`, `ServiceOrderConcurrencyIT`, `ServiceOrderPersistenceIT`, `StockServiceTest`, testes de cadastros, `SecurityFilterIT` e `OAuth2GrantIT`. Teste existente não comprova regra ainda não modelada.

Adicionar testes de autorização HTTP real e ausência de efeitos em 403; transições parametrizadas; rollback; dois escritores concorrentes; cancelamento repetido; snapshot após edição cadastral; inativação preservando histórico; autorização parcial e recusa; transferência que falha no meio; descarte parcial e retenção fundamentada. Para identidade, distinguir JWT simulado de token assinado validado pelo decoder real.

Critério de entrega: requisito rastreável, contrato atualizado, migration compatível com dados legados, testes pertinentes executados com resultado registrado e nenhum dado sensível real em fixtures/logs. A homologação final inclui carga e recuperação em ambiente isolado. Este documento é o plano; nenhuma dessas implementações ou execuções é declarada concluída aqui.

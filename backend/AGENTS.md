# Orientações para agentes — MechanicFlow backend

## Contexto

MechanicFlow é um sistema de gerenciamento de oficinas mecânicas. Este repositório contém o backend, em estágio avançado de desenvolvimento. Antes de alterar um fluxo, examine suas regras no service, nas validações, nas entidades e nas migrations correspondentes. Não estabeleça regras de negócio com base apenas no nome de um método ou endpoint.

## Arquitetura

- Aplicação Spring Boot organizada por domínio em `src/main/java/com/devfelipemilhomes`.
- Os domínios principais são `client`, `vehicle`, `professional`, `role`, `part`, `serviceItem`, `stock`, `serviceOrder` e `appUser`.
- Cada domínio usa, conforme a necessidade, controller REST, service, repository JPA, entidade, DTOs, mapper e validator.
- `security`, `validation`, `exception` e `config` contêm componentes transversais.
- As migrations Flyway ficam em `src/main/resources/db/migration`; os testes ficam em `src/test`.

## Tecnologias e convenções existentes

- Java 21, Maven Wrapper, Spring Boot, Spring MVC, Bean Validation, Spring Data JPA, PostgreSQL e Flyway.
- Spring Security com OAuth2/OIDC e JWT; MapStruct para parte dos mapeamentos; OpenAPI para a API.
- Siga a organização por domínio e o estilo dos arquivos vizinhos. Preserve nomes públicos e nomes de tabelas/colunas existentes, inclusive grafias legadas, salvo quando a tarefa exigir uma mudança coordenada.
- Use DTOs nas fronteiras HTTP. Mantenha regras de negócio nos services e validators, e alterações de esquema em novas migrations versionadas. Não edite migrations já aplicadas para mudar o esquema.
- Ao alterar uma operação que combina gravações, verifique seu limite transacional e o efeito de falhas intermediárias.

## Regras que exigem atenção

- Ordens de serviço relacionam cliente, veículo e profissional responsável. Peças e serviços associados registram preço na associação.
- Reservas, consumo e devoluções de peças afetam o estoque e seu histórico de movimentações. Considere conjuntamente as quantidades em estoque, as reservas da ordem e as restrições do banco.
- O código restringe alterações de uma ordem ao profissional responsável e impede sua conclusão ou cancelamento enquanto houver reserva de peça não consumida. Confirme o comportamento exato antes de estender as transições de estado.
- Permissões dependem do escopo OAuth2 e das funções aplicadas nos services. Avalie o caminho HTTP completo ao alterar autenticação ou autorização.
- Há regras complementares em DTOs, validators e restrições SQL. Uma validação em apenas uma dessas camadas não substitui a verificação das demais.

## Segurança e dados sensíveis

- Não leia, copie, registre ou publique credenciais, arquivos `.env` reais, keystores, chaves privadas, tokens ou dados pessoais reais.
- Use configuração e dados próprios do ambiente de desenvolvimento ou teste. Não inclua segredos em código, documentação, logs, testes ou commits.
- Não desative controles de autenticação ou autorização para facilitar uma alteração ou um teste.

## Comandos

Execute comandos de build, testes ou inicialização somente quando a tarefa os autorizar. Eles podem exigir variáveis de ambiente, PostgreSQL e material de assinatura configurados.

- Unitários (JUnit e Mockito): `./mvnw test`. Use o sufixo `Test` no pacote do domínio.
- Suíte completa: `./mvnw clean verify`. O Failsafe executa as classes `*IT` com PostgreSQL descartável via Testcontainers. O processo precisa acessar o daemon Docker.
- Para executar a mesma suíte em uma máquina sem acesso ao Docker, use `./mvnw clean verify -Dmechanicflow.test.embedded=true`. Esse modo inicia um processo PostgreSQL temporário em loopback. A suíte fornece conexão, identidade e material de assinatura de teste.
- Consulte os resultados em `target/surefire-reports` e `target/failsafe-reports`. O relatório de cobertura combinada fica em `target/site/jacoco/index.html`. Use `clean verify` para medir apenas a execução atual.
- Build: `./mvnw package`
- Execução local: `./mvnw spring-boot:run`

O `Dockerfile` define o build e a imagem de execução. Não há arquivo Compose neste diretório.

## Alterações e verificação

- Faça mudanças limitadas ao objetivo solicitado e preserve as decisões arquiteturais existentes.
- Antes de implementar, defina o comportamento observável, confira os caminhos de erro e prefira mudanças pequenas que mantenham controllers, services, DTOs, banco e documentação coerentes.
- Não use `assert` da linguagem Java para validar entrada, identidade ou invariantes que precisem valer em produção; trate falhas explicitamente.
- Para mudanças de comportamento, atualize ou acrescente testes pertinentes quando autorizado. Cubra também as restrições do banco e a autorização quando fizerem parte do fluxo.
- Escolha testes unitários para regras isoladas e testes de integração para filtros HTTP, transações, migrations e restrições SQL. Diferencie JWT simulado de token assinado e validado pelo decoder real; verifique resultados e ausência de efeitos indevidos.
- Use dados de teste sintéticos e isolados. Não afrouxe filtros ou autorização nos testes; mantenha o ambiente de teste representativo do fluxo de produção.
- Atualize as anotações OpenAPI e a documentação pertinente quando alterar contratos ou comportamento documentado.
- Relate o que foi alterado, como foi verificado e o que permanece sem validação. Não apresente análise estática como resultado de teste executado.
- Se a regra desejada for ambígua, exponha a evidência encontrada e peça esclarecimento antes de fixar uma nova decisão de negócio.

## Revisão de segurança

- Ao alterar autenticação ou autorização, confira a ordem das `SecurityFilterChain`, os matchers de todos os endpoints envolvidos e as regras de método, escopo, papel e identidade do recurso.
- Em OAuth2/OIDC e JWT, examine vínculo com conta local, estado do usuário, PKCE, redirecionamentos, ciclo de tokens, assinatura, emissor, validade e claims exigidos pelo contrato. Preserve a proteção de sessão e CSRF onde aplicável.
- Avalie exposição de Actuator, OpenAPI e endpoints OAuth2; não use serviços externos ou dados reais para testar autenticação sem autorização específica.

As skills locais para essas tarefas estão em `skills/spring-boot-testing/SKILL.md` e `skills/security-review/SKILL.md`.

## Git e operações destrutivas

- Não altere histórico, remotos ou branches sem autorização explícita. Não execute `reset`, `clean`, `push --force` nem descarte alterações existentes sem autorização.
- Verifique o estado do trabalho antes de editar e preserve mudanças que já estejam no workspace.
- Não altere bancos de dados ou outros ambientes compartilhados sem autorização.

## Referências

- Dependências e versão da plataforma: `pom.xml`.
- Configuração da aplicação e observabilidade: `src/main/resources/application.yaml`.
- Esquema e restrições: `src/main/resources/db/migration`.
- Segurança: `src/main/java/com/devfelipemilhomes/security`.
- API: controllers, DTOs e anotações OpenAPI nos pacotes de domínio.

Não há diretório `docs` ou README neste backend no momento da criação deste arquivo. Se forem adicionados, consulte-os e mantenha este arquivo como orientação breve, sem duplicar sua documentação.

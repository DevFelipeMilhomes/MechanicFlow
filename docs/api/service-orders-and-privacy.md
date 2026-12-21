# Contratos de OS e pedidos de privacidade

Atualizado em 20/12/2026. Todos os caminhos abaixo exigem JWT com escopo `mechanicflow.api`. As ações de OS exigem papel `MECANICO` e profissional responsável; pedidos de privacidade indicam papéis específicos.

## Serviços da ordem

`POST /api/service-orders/{id}/service-items` registra um serviço proposto na ordem `OPEN` ou `IN_PROGRESS`. A proposta inicia com `authorizationStatus=PROPOSED` e não pode ser executada. A resposta de consulta da OS expõe o estado da decisão e `executedAt` por serviço.

`POST /api/service-orders/{id}/service-items/{serviceItemId}/decision` recebe `decision` (`AUTHORIZED` ou `REJECTED`) e `clientDecisionReference` não vazio. O backend registra data e profissional que lançou a decisão. A decisão é única para aquela proposta; correção ou reconsideração ainda requer um fluxo futuro. O campo de referência é uma anotação operacional, não uma assinatura digital nem comprovação independente de identidade do cliente.

`POST /api/service-orders/{id}/service-items/{serviceItemId}/execution` marca como executado somente um serviço `AUTHORIZED` numa OS `IN_PROGRESS`. O comando rejeita repetição e serviços recusados ou pendentes. O início da OS exige ao menos um serviço autorizado quando existem propostas. A conclusão exige que todas as propostas tenham decisão e que os serviços autorizados estejam executados. Serviço adicional pode ser proposto em OS ativa; a autorização anterior não o inclui.

Os dados iniciais de cliente, placa, modelo, proprietário e profissional são copiados para campos históricos na criação pela API. Ordens antigas sem snapshot são marcadas com `legacySnapshotUnavailable=true`; não é possível inferir com segurança os valores antigos a partir dos cadastros atuais.

## Pedidos de privacidade

`POST /api/privacy-requests` permite a GERENTE ou RECEPCIONISTA registrar `subjectType` (`CLIENT`, `VEHICLE`, `PROFESSIONAL`), `subjectId`, `requestType` (`ACCESS`, `CORRECTION`, `ERASURE`) e `details`. A API verifica que o registro existe. A identificação e a legitimidade do solicitante devem ser verificadas no atendimento; o endpoint não faz essa verificação por conta própria.

`GET /api/privacy-requests/pending` e `GET /api/privacy-requests/{id}` são restritos a GERENTE. `POST /api/privacy-requests/{id}/decision` recebe `decision` (`APPROVED` ou `DENIED`) e `reason`; registra profissional e data. A decisão não pode ser repetida.

`POST /api/privacy-requests/{id}/execute-erasure` exige GERENTE e pedido `ERASURE` aprovado. A execução atual exclui apenas cliente ou veículo sem OS relacionada, marcando o pedido `COMPLETED` na mesma transação. Se houver OS, o comando responde conflito e mantém o pedido aprovado para análise. Pedidos sobre profissionais, acesso, correção e dados presentes em histórico ainda não têm execução específica. Os endpoints diretos `DELETE /api/clients/{id}` e `DELETE /api/vehicles/{id}` respondem conflito para impedir contorno desse fluxo.

Não há rotina automática de exclusão nem prazo universal configurado. O status `APPROVED` registra decisão, enquanto `COMPLETED` registra execução da exclusão suportada. A API não representa uma política jurídica de retenção aprovada.

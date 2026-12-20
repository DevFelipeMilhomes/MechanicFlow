---
name: spring-boot-testing
description: Planejar, criar e executar testes unitários e de integração em aplicações Spring Boot, com cobertura de contratos, regras de negócio, persistência e segurança. Use quando a tarefa envolver testes Spring Boot.
---

# Testes Spring Boot

Antes de escrever testes, leia o fluxo real no controller, service, validator, entidade, configuração e migrations relevantes. Identifique os comportamentos já cobertos e os riscos ainda sem prova. Quando a regra esperada for ambígua, registre a evidência e peça uma decisão antes de fixá-la em um teste.

Escolha o menor nível que prove o comportamento: JUnit e Mockito para lógica isolada; testes Spring MVC com filtros ativos para contrato e autorização HTTP; integração com banco descartável para JPA, Flyway, transações e restrições SQL. Não use mocks de autenticação para alegar que assinatura, expiração ou emissor de JWT foram validados. Para esses casos, envie tokens assinados pelo caminho HTTP real.

Descreva cenários com entrada, ação e resultado observável. Cubra sucesso, rejeição, limites, efeitos colaterais e ausência de gravação após falha quando aplicáveis. Em autorização, exercite usuário anônimo, token inválido, escopo e papel insuficientes, acesso permitido e restrições por identidade ou recurso. Prefira dados sintéticos, determinísticos e isolados; não use credenciais reais nem exponha tokens em logs ou relatórios.

Siga as convenções do projeto para nomes, fixtures e comandos. Execute build ou testes somente quando a tarefa autorizar. Para verificar cobertura da execução atual, use uma execução limpa e confira relatórios, falhas e testes ignorados. Relate o que foi executado, o resultado e qualquer cenário que ainda não foi validado. Cobertura numérica complementa a revisão dos comportamentos; ela não substitui asserções úteis.

# API de estudos: REST, maturidade de Richardson e HATEOAS

Este projeto permite estudar Java 21 e Spring Boot 3.4.0 por meio de uma API de cadastros de pessoas e livros. Este guia explica o contrato encontrado no código, os conceitos de REST e as evidências relacionadas aos níveis 0, 1, 2 e 3 do Modelo de Maturidade de Richardson.

**Diagnóstico da revisão:** existem recursos identificados por URIs, operações com diferentes métodos HTTP e tratamentos de status que evidenciam a base do nível 2. Também existem mecanismos concretos de HATEOAS, como DTOs com links e coleções com `PagedModel`. Entretanto, há inconsistências nos links, na paginação de livros e na descrição das ações. A implementação do nível 3 é parcial; esta revisão não comprova uma API integralmente RESTful.

## Como esta documentação foi produzida

Revisão estática realizada em **19/10/2026**, após a leitura de [AGENTS.md](AGENTS.md), considerando também as alterações locais ainda não commitadas. Foram examinados controllers, interfaces OpenAPI, services, DTOs, entidades, repositories, mapper, tratamento de exceções, configurações, dependências, migrations de estrutura e testes relevantes.

O levantamento antigo do `AGENTS.md` descreve listagens sem paginação. O código atual já contém paginação de pessoas e livros e busca de pessoas por nome; este guia considera essas implementações mais recentes.

A aplicação, os testes, os containers e as migrations não foram executados nesta revisão. Portanto, os status e formatos descritos representam o comportamento definido ou pretendido pelo código, sem comprovação em execução. Problemas de inicialização e serialização podem impedir uma resposta normal. Nenhuma classe Java, configuração, dependência, migration ou teste foi alterado para elaborar esta documentação.

Os termos usados ao longo do guia têm os seguintes sentidos:

| Classificação | Significado |
| --- | --- |
| **Implementado no código** | Existe um caminho de implementação identificável; não significa que passou em testes nesta revisão. |
| **Parcial ou inconsistente** | Existem partes implementadas, acompanhadas de lacunas ou defeitos observáveis. |
| **Melhoria recomendada** | Proposta de evolução; não pertence ao contrato atual e não foi aplicada. |

## Índice

- [1. Domínio e componentes](#1-domínio-e-componentes)
- [2. Conceitos de REST aplicados ao projeto](#2-conceitos-de-rest-aplicados-ao-projeto)
- [3. Contrato HTTP encontrado](#3-contrato-http-encontrado)
- [4. Modelo de Maturidade de Richardson](#4-modelo-de-maturidade-de-richardson)
- [5. HATEOAS: implementação e limitações](#5-hateoas-implementação-e-limitações)
- [6. Exemplos para estudar o contrato atual](#6-exemplos-para-estudar-o-contrato-atual)
- [7. Estado atual e melhorias recomendadas](#7-estado-atual-e-melhorias-recomendadas)
- [8. O que os testes permitem afirmar](#8-o-que-os-testes-permitem-afirmar)
- [9. Roteiro de estudo e referências](#9-roteiro-de-estudo-e-referências)

## 1. Domínio e componentes

### 1.1 Recursos existentes e relacionamentos

| Recurso | Coleção | Identificação individual | Dados do DTO |
| --- | --- | --- | --- |
| Pessoa | `/api/person/v1` | `/api/person/v1/{id}` | `id`, `firstName`, `lastName`, `address`, `gender`, `enabled` |
| Livro | `/api/book/v1` | `/api/book/v1/{id}` | `id`, `author`, `title`, `price`, `launchDate` |

As classes [Person] e [Book] são entidades JPA independentes. Não há associações JPA entre elas nem um fluxo de empréstimo, devolução ou reserva. `Book.author` é uma `String`; não aponta para uma pessoa cadastrada. `Person.enabled` indica a ativação do cadastro e não representa uma conta autenticada.

Os links atuais relacionam a representação de um recurso às suas consultas e operações. Por exemplo, uma pessoa possui um link para sua consulta individual e outro para a coleção de pessoas. Isso é um relacionamento de navegação da API; não cria uma associação entre tabelas nem significa que uma pessoa possui livros.

### 1.2 Responsabilidades e fluxo

```mermaid
flowchart LR
    C[Cliente HTTP] --> CT[Controller]
    CT --> S[Service]
    S --> R[Repository]
    R --> DB[(MySQL via JPA)]
    DB --> R
    R --> S
    S --> D[Dozer: entidade para DTO]
    D --> H[Links e modelo de resposta]
    H --> CT
    CT --> J[Conversor HTTP]
    J --> C
```

| Componente | Responsabilidade observada | Evidência |
| --- | --- | --- |
| Controllers | Recebem parâmetros e corpos, escolhem a operação e devolvem a resposta. | [PersonController], [BookController] |
| Services | Consultam e alteram registros, convertem objetos e acrescentam links. | [PersonService], [BookService] |
| Repositories | Acessam entidades e executam consultas paginadas; pessoas também têm desativação e busca por nome. | [PersonRepository], [BookRepository] |
| Entidades | Mapeiam as tabelas `person` e `books`. | [Person], [Book] |
| DTOs | Definem os dados transportados e herdam suporte a links. | [PersonDTO], [BookDTO] |
| Mapper | Usa Dozer para converter objetos com propriedades correspondentes. | [ObjectMapper] |
| Tratamento de erros | Converte exceções de domínio em 404/400 e outras exceções atendidas pelo handler em 500. | [CustomEntityResponseHandler] |
| Configuração web | Define negociação de conteúdo e a configuração CORS, que contém inconsistências. | [WebConfig] |
| Documentação OpenAPI | Descreve operações e schemas; há divergências com os retornos atuais. | [PersonControllerDoc], [BookControllerDoc], [OpenApiConfig] |

Na consulta individual de pessoa, `PersonController.findById` chama `PersonService.findById`. O serviço usa `repository.findById`, transforma ausência em `ResourceNotFoundException`, converte a entidade em `PersonDTO`, chama `addHateoasLinks` e devolve o DTO. A infraestrutura MVC serializa o objeto para o corpo HTTP.

Na listagem, os controllers montam um `PageRequest`; os repositories devolvem uma `Page`; os serviços usam `PagedResourcesAssembler` para produzir `PagedModel<EntityModel<DTO>>`. A implementação específica de livros tem um defeito de conversão descrito na seção 5.6.

Essa organização em camadas facilita acompanhar uma requisição, mas não determina o nível de maturidade REST. O modelo avalia a interface HTTP e a hipermídia, não a quantidade de camadas Java.

## 2. Conceitos de REST aplicados ao projeto

### 2.1 REST e suas restrições arquiteturais

REST significa *Representational State Transfer*. É um estilo arquitetural para sistemas distribuídos. Suas restrições incluem cliente-servidor, comunicação stateless, cache, interface uniforme e sistema em camadas; código sob demanda é opcional. A interface uniforme envolve identificar recursos, manipulá-los por representações, usar mensagens autodescritivas e orientar transições por hipermídia. [Fonte: tese de Roy Fielding, capítulo 5](https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm).

| Restrição | Relação com o projeto |
| --- | --- |
| Cliente-servidor | Controllers expõem uma interface HTTP para clientes externos. Não há frontend neste repositório. |
| Stateless | Os métodos recebem os dados necessários por URI, parâmetros e corpo; não foi encontrado uso de `HttpSession` nos componentes examinados. |
| Cache | Não há política explícita da aplicação com `Cache-Control`, ETag ou requisições condicionais. A ausência dessas implementações não prova que todo cache HTTP esteja desabilitado. |
| Interface uniforme | Há recursos, métodos, status e representações; a semântica de algumas operações e links ainda precisa de ajustes. |
| Sistema em camadas | Não foi validada uma implantação com intermediários. As camadas Controller/Service/Repository não comprovam, por si, essa restrição da comunicação distribuída. |
| Código sob demanda | Não há mecanismo identificado; essa restrição é opcional. |

`@RestController` faz o Spring escrever retornos no corpo HTTP. Essa anotação não verifica as restrições REST. JSON, CRUD, Swagger e uma organização em camadas também não bastam para afirmar conformidade completa.

### 2.2 Recursos e URIs

Um recurso é algo identificável pela interface. No projeto, uma pessoa, um livro, a coleção de pessoas e o resultado de uma busca são exemplos. A entidade JPA é uma escolha interna de implementação; o cliente interage com o recurso por sua URI e representação.

Observe estas referências do contrato atual:

```text
/api/person/v1/10
/api/book/v1/20
/api/person/v1?page=0&size=12&direction=asc
/api/person/v1/findPeopleByName/Ana?page=0&size=12&direction=asc
```

As duas primeiras identificam recursos individuais. As demais identificam consultas à coleção com seleção de página e, no último caso, filtro por nome. O caminho contém versionamento `/v1`, mas não existe neste código uma estratégia de convivência entre versões.

O segmento `findPeopleByName` descreve uma operação. Como melhoria de modelagem, a busca poderia ser expressa por parâmetros da coleção, por exemplo `/api/person/v1?firstName=Ana`. Essa alternativa não está implementada. Usar substantivos no plural também seria uma convenção possível; manter `person` e `book` no singular não define sozinho a maturidade da API.

### 2.3 Stateless: estado do recurso e estado da interação

Cada requisição precisa trazer o contexto necessário para ser interpretada. No projeto, `GET /api/person/v1/10` informa o ID; uma consulta paginada informa `page`, `size` e `direction`; um PUT informa os dados e o ID no corpo. O serviço não precisa lembrar qual pessoa o cliente consultou anteriormente.

Persistir `enabled=false` no MySQL mantém **estado do recurso**, algo compatível com REST. Manter no servidor uma sessão que registre qual pessoa o usuário está editando para interpretar a próxima requisição seria **estado da interação do cliente**. Uma transação de banco durante uma chamada também não equivale a uma sessão entre chamadas.

Os componentes examinados têm uma estrutura compatível com comunicação stateless. Esta é uma conclusão limitada à análise estática: não foi inspecionado tráfego nem comprovada a configuração de toda a infraestrutura em execução. Não há autenticação implementada; a simples ausência de login não comprova stateless.

### 2.4 Representações e negociação de conteúdo

O cliente recebe uma representação, como um documento JSON, e não a instância Java mantida pelo Hibernate. [PersonDTO] e [BookDTO] separam os dados HTTP do mapeamento das entidades. Eles estendem `RepresentationModel`, possibilitando incluir dados e links na mesma resposta.

| Elemento | Função no contrato |
| --- | --- |
| `Content-Type` da requisição | Informa o formato do corpo enviado, como `application/json`. |
| `Accept` | Informa quais formatos o cliente aceita na resposta. |
| `Content-Type` da resposta | Identifica o formato efetivamente devolvido pelo servidor. |
| `consumes` | Restringe os formatos de entrada anunciados pelo método do controller. |
| `produces` | Restringe os formatos de resposta anunciados pelo método do controller. |

Os endpoints de domínio anunciam JSON, XML e YAML em `produces`; POST e PUT também os anunciam em `consumes`. JSON é o padrão de [WebConfig], que respeita `Accept` e desabilita seleção por parâmetro com `favorParameter(false)`. O exemplo comentado de `?mediaType=...` não é configuração ativa.

JSON e XML têm dependências de serialização presentes. Para YAML há uma classe [YamlJackson2HttpMessageConverter], mas não foi encontrado registro explícito como bean ou conversor MVC. Ela também não configura explicitamente o suporte a `LocalDateTime`. O suporte YAML é, portanto, **parcial**, especialmente para livros; declarar o media type no controller não instala um conversor.

`BookDTO.launchDate` é `LocalDateTime`, sem fuso horário, e `price` é `Double`. `Serializable` nos DTOs não é o mecanismo responsável pelo JSON; essa serialização é realizada pelos conversores HTTP/Jackson.

### 2.5 Métodos HTTP, segurança e idempotência

Um método **seguro** não solicita alteração de estado do recurso. **Idempotência** significa que repetir uma requisição tem o mesmo efeito pretendido no servidor que executá-la uma vez; as respostas não precisam ser idênticas. GET é seguro e idempotente; PUT e DELETE são idempotentes. POST não oferece essa garantia geral. [Fonte: RFC 9110, propriedades dos métodos](https://www.rfc-editor.org/rfc/rfc9110.html#section-9.2).

| Método | Uso encontrado | Observação sobre o contrato |
| --- | --- | --- |
| GET | Consultar pessoa/livro, listar páginas e buscar pessoas por nome. | Esses caminhos não solicitam alteração dos cadastros. Logs incidentais não transformam uma consulta em uma operação de escrita de domínio. |
| POST | Converter e salvar pessoa/livro. | Não há mecanismo de idempotência. O serviço também não rejeita nem limpa um ID recebido antes de chamar `save`. |
| PUT | Atualizar dados do registro identificado pelo ID do corpo. | O alvo HTTP é a coleção, embora o serviço altere um membro. Não representa uma substituição da coleção identificada pela URI. |
| PATCH | Desativar uma pessoa pelo ID da URI. | Operação fixa, sem corpo de patch; sempre solicita `enabled=false`. |
| DELETE | Excluir fisicamente pessoa/livro pelo ID da URI. | Após a primeira exclusão, uma repetição encontra o recurso ausente e segue o fluxo 404. Isso é compatível com idempotência do efeito. |

PATCH não é necessariamente idempotente. A operação específica de desativação deste projeto é idempotente quanto ao valor de `enabled`: atribuir `false` novamente mantém o mesmo estado. Isso não significa que ela seja um mecanismo genérico de atualização parcial. O contrato não implementa documentos JSON Patch ou JSON Merge Patch. [Fonte: RFC 5789, seção 2](https://www.rfc-editor.org/rfc/rfc5789.html#section-2).

Uma evolução recomendada seria identificar o membro na URI do PUT, como `PUT /api/person/v1/{id}`, e definir os campos substituídos. Se a intenção for alteração parcial, o contrato de PATCH deve descrever os dados aceitos. Essas mudanças não foram aplicadas.

### 2.6 Códigos de status e mensagens autodescritivas

O status informa o resultado HTTP e permite ao cliente reagir sem depender apenas de mensagens textuais. Neste código há caminhos para 200, 204, 400, 404 e 500. `201 Created` com `Location` seria uma melhoria para criações bem-sucedidas; atualmente POST devolve 200. O uso de 200 em um POST, isoladamente, não demonstra ausência do nível 2. [Fonte: RFC 9110, códigos de status](https://www.rfc-editor.org/rfc/rfc9110.html#section-15).

As tabelas seguintes descrevem os retornos encontrados nos controllers e no handler. Anotações `@ApiResponse` documentam intenções, mas não impõem status à execução.

## 3. Contrato HTTP encontrado

### 3.1 Pessoas

Fonte: [PersonController] e [PersonService]. Prefixo: `/api/person/v1`.

| Método | Caminho após o prefixo | Entrada | Sucesso definido | Comportamento e ausência |
| --- | --- | --- | --- | --- |
| GET | Sem sufixo | `page`, `size`, `direction` opcionais. | 200, `PagedModel<EntityModel<PersonDTO>>`. | Lista uma página, incluindo pessoas desativadas. |
| GET | `/findPeopleByName/{firstName}` | Nome na URI e os mesmos parâmetros de paginação. | 200, modelo paginado. | Busca por trecho de `firstName`; ausência de resultados não gera 404. Há problema nos links da busca. |
| GET | `/{id}` | ID na URI. | 200, `PersonDTO`. | ID inexistente gera `ResourceNotFoundException`, tratada como 404. |
| POST | Sem sufixo | `PersonDTO` no corpo. | 200, `PersonDTO` salvo com links. | Converte e chama `save`; não atribui um padrão Java a `enabled`. |
| PUT | Sem sufixo | `PersonDTO` com `id` no corpo. | 200, `PersonDTO` com links. | Atualiza `firstName`, `lastName`, `address` e `gender`; não copia `enabled`. ID inexistente gera 404. |
| PATCH | `/{id}` | ID na URI; sem corpo necessário. | 200, `PersonDTO` com links. | Define `enabled=false`. ID inexistente gera 404. |
| DELETE | `/{id}` | ID na URI. | 204, sem corpo. | Exclui fisicamente. ID inexistente gera 404. |

Não existe rota de reativação. PUT não reativa uma pessoa, mesmo que o cliente envie `enabled=true`. Os serviços de criação e atualização verificam DTO inteiro nulo, mas não validam campos com Bean Validation. Um ID ausente no corpo do PUT não equivale a um ID inexistente: não há tratamento específico para esse caso antes de chamar o repository.

### 3.2 Livros

Fonte: [BookController] e [BookService]. Prefixo: `/api/book/v1`.

| Método | Caminho após o prefixo | Entrada | Sucesso definido | Comportamento e ausência |
| --- | --- | --- | --- | --- |
| GET | Sem sufixo | `page`, `size`, `direction` opcionais. | Controller declara 200 com `PagedModel<EntityModel<BookDTO>>`. | Paginação parcialmente implementada: a conversão dos itens está incorreta e não chama o helper de links. |
| GET | `/{id}` | ID na URI. | 200, `BookDTO` com links. | ID inexistente lança `RuntimeException`; no handler genérico, o resultado é 500. |
| POST | Sem sufixo | `BookDTO` no corpo. | 200, `BookDTO` salvo com links. | Converte e chama `save`. |
| PUT | Sem sufixo | `BookDTO` com `id` no corpo. | 200, `BookDTO` com links. | Atualiza `author`, `launchDate`, `price` e `title`. ID inexistente gera 404. |
| DELETE | `/{id}` | ID na URI. | 204, sem corpo. | Exclui fisicamente. ID inexistente gera 404. |

Não existem PATCH de livros nem busca de livros por nome/título implementados. Não se deve generalizar o comportamento da listagem de pessoas para a de livros: os serviços possuem caminhos de conversão diferentes.

### 3.3 Paginação, ordenação e busca por nome

| Parâmetro | Padrão literal nos controllers | Efeito atual |
| --- | --- | --- |
| `page` | `0` | Índice iniciado em zero. `page=1` é a segunda página. |
| `size` | `12` | Tamanho solicitado da página; não há limite máximo explícito nos métodos. |
| `direction` | `"12"` | Apenas `desc`, sem diferenciar maiúsculas/minúsculas, seleciona DESC. Qualquer outro valor, inclusive o padrão `"12"`, seleciona ASC. |

Pessoas são ordenadas por `firstName`; livros, por `title`. O parâmetro público é `direction`, e não um campo de ordenação livre. Os controllers constroem o `PageRequest` explicitamente; não há leitura de um `sort` fornecido pelo cliente. Também não há desempate explícito por ID para nomes/títulos iguais.

Valores como `page=-1` e `size=0` são incompatíveis com `PageRequest.of`. Os controllers não os validam com um tratamento dedicado; a exceção de argumento pode alcançar o handler genérico e resultar em 500. Não há evidência de um contrato implementado de 400 para toda entrada de paginação inválida.

Em [PersonRepository], a busca usa:

```java
@Query("SELECT p FROM Person p WHERE p.firstName LIKE LOWER(CONCAT ('%', :firstName, '%'))")
Page<Person> findPeopleByName(@Param("firstName") String firstName, Pageable pageable);
```

O padrão procura o nome informado em qualquer posição, sem filtrar `enabled`. O `LOWER` é aplicado ao padrão, não a `p.firstName`; portanto, não se pode prometer uma busca independente de maiúsculas/minúsculas sem considerar a collation do banco. `%` e `_` recebidos no nome não têm escape explícito contra seu significado de curingas do `LIKE`.

Uma página vazia segue o caminho 200 com modelo paginado, quando a conversão é concluída. Não existe desvio nos controllers para responder 204. O formato JSON exato da página vazia e de seu conteúdo não foi verificado em execução.

### 3.4 Logs e documentação da API

| Método | Caminho | Evidência e alcance |
| --- | --- | --- |
| GET | `/test-log` | [TestLogController] retorna `Test Log` e emite chamadas de log; sucesso normal 200. |
| GET | `/swagger-ui/index.html` | Caminho usado pelo teste [SwaggerIntegrationTest]; disponibilidade não validada nesta revisão. |
| GET | `/v3/api-docs` | Caminho padrão esperado pela dependência Springdoc; não é um controller de domínio implementado no projeto. |

`@RestController("/api/test/v1")` atribui nome ao bean de logs; não cria um prefixo HTTP. O caminho encontrado é `/test-log`, sem `/api/test/v1`.

As interfaces OpenAPI ainda descrevem as listagens como arrays de DTOs, embora os métodos retornem modelos paginados. Também anunciam 204 em consultas e 200 com DTO no DELETE, sem esses retornos normais nos controllers. Os anúncios de 401 não representam autenticação implementada.

### 3.5 Tratamento de erros

| Situação atendida | Status definido | Fonte |
| --- | --- | --- |
| `ResourceNotFoundException` | 404 | Handler dedicado em [CustomEntityResponseHandler]. |
| `RequiredObjectIsNullException` | 400 | Handler dedicado; a própria exceção possui `@ResponseStatus(NOT_FOUND)`, em divergência com ele. |
| Outra `Exception` atendida pelo handler genérico | 500 | Inclui a exceção genérica usada na consulta de livro ausente. |

O corpo desses handlers é o record [ExceptionResponse], com as propriedades `timestemp`, `message` e `details`. A grafia real é `timestemp`. O tipo do primeiro campo é `Date`; não foi capturado seu formato serializado. A descrição da requisição é obtida com `request.getDescription(false)`.

A ausência de pessoa usa a mensagem `No records found for this ID!`. A consulta de livro usa `No records found for) this ID!`, com um parêntese adicional. O handler usa a mensagem da exceção; não há um catálogo estável de códigos de erro de aplicação.

Um corpo HTTP ausente, JSON malformado ou erro de conversão pode ser tratado pela infraestrutura MVC antes de entrar no service. Assim, a verificação `person == null` não define sozinha todos os erros de entrada. Os erros da classe base `ResponseEntityExceptionHandler` e as rejeições CORS também não têm garantia de usar o record acima.

## 4. Modelo de Maturidade de Richardson

O modelo organiza a evolução da interface em quatro níveis: 0, transporte HTTP; 1, recursos; 2, semântica HTTP; 3, hipermídia. O nível 3 é o mais alto **dentro desse modelo**. A expressão informal “glória do REST” remete a esse objetivo, mas não funciona como uma certificação de todas as restrições arquiteturais. [Fonte primária: Leonard Richardson, apresentação da heurística de maturidade](https://www.crummy.com/writing/speaking/2008-QCon/act3.html).

Os níveis são cumulativos. Ter identificadores de recursos continua sendo relevante quando a API passa a usar métodos HTTP e hipermídia. Isso não significa que um endpoint deva implementar todos os verbos: uma consulta pode ser somente de leitura, e um recurso pode não oferecer PATCH.

### 4.1 Nível 0: HTTP como transporte de chamadas

Nesse nível, a interface trata HTTP principalmente como um canal para enviar comandos de aplicação. A operação é escolhida dentro da mensagem, frequentemente concentrada em uma única URI e um único método.

**Exemplo exclusivamente didático, não implementado no projeto:** se os cadastros fossem expostos por um único endpoint de chamadas, uma busca poderia ser expressa assim:

```http
POST /rpc HTTP/1.1
Content-Type: application/json

{"operation":"findPersonById","id":10}
```

Para criar um livro, o cliente enviaria outra operação no corpo ao mesmo `/rpc`. O método HTTP não permitiria distinguir uma consulta de uma alteração; a semântica estaria concentrada no protocolo particular definido no corpo.

**Relação com o código real:** não existe `/rpc` nem um despachante por campo `operation`. `PersonController` usa `GET /api/person/v1/{id}` e `BookController` possui seu próprio prefixo. Esses caminhos dão evidências de uma interface que já incorpora os conceitos dos níveis seguintes.

Os métodos Java `findById`, `create` e `delete` não transformam a API em nível 0: eles são nomes internos. O que importa é como a operação é apresentada ao cliente HTTP. Tampouco `/test-log`, isoladamente, permite classificar toda a aplicação nesse nível.

### 4.2 Nível 1: recursos identificados por URIs

O primeiro avanço é dar identidade aos elementos do domínio e às suas coleções. Assim, o cliente consegue se referir a uma pessoa específica ou a um livro específico sem depender de uma única caixa de comandos.

**Evidências implementadas:** `@RequestMapping("/api/person/v1")` e `@RequestMapping("/api/book/v1")` distinguem as coleções. Os respectivos mapeamentos `/{id}` identificam membros. A pessoa 10 e o livro 10 são recursos diferentes, mesmo que tenham o mesmo valor numérico de ID.

As classes `Person` e `Book` ajudam a implementar esses recursos, mas a existência de entidades JPA, sozinha, não seria prova do nível 1. A evidência está nos caminhos públicos dos [controllers][PersonController] e no modo como eles selecionam o recurso.

**Contraste didático com um serviço limitado ao nível 1:** ele poderia ter `/api/person/v1/10`, mas ainda usar POST com um comando no corpo tanto para ler quanto para excluir essa pessoa. Esse comportamento hipotético não é o contrato atual: neste projeto, consulta e exclusão usam GET e DELETE.

O critério não exige uma relação pessoa–livro. Recursos independentes também podem ter identidade e ser navegáveis. Renomear `person` para `people` seria uma decisão de nomenclatura; não acrescentaria sozinho uma capacidade de maturidade.

### 4.3 Nível 2: aproveitar a semântica de HTTP

O nível 2 combina a identificação dos recursos com métodos e respostas HTTP que comunicam a intenção e o resultado da interação. É nesse ponto que a distinção entre consulta, criação, substituição/atualização e exclusão passa a ser visível na própria interface.

**Exemplos reais do código:**

```http
GET /api/person/v1/10 HTTP/1.1
Accept: application/json
```

Essa requisição seleciona uma pessoa e solicita sua representação. [PersonService] usa `ResourceNotFoundException` quando o ID não existe; o handler dedicado define 404. No caminho normal, o controller devolve o DTO e o status esperado é 200.

```http
DELETE /api/book/v1/20 HTTP/1.1
```

Quando a exclusão é concluída, [BookController] usa explicitamente `ResponseEntity.noContent().build()`: 204, sem corpo. O mesmo caminho com um ID ausente segue o tratamento 404 do serviço.

Também existem POST para salvar, PUT para atualizar e PATCH para desativar uma pessoa. Os formatos de entrada/saída são anunciados e há negociação por cabeçalhos. Essas são evidências concretas dos mecanismos associados ao nível 2.

**Limitações encontradas:** o PUT altera um membro a partir do ID do corpo, embora a URI identifique a coleção; o PUT de pessoas preserva `enabled` em vez de substituir todos os dados de entrada; a consulta de livro ausente gera 500; e há anúncios OpenAPI incompatíveis com os controllers. O POST retorna 200 e não informa `Location`, oportunidade de tornar a criação mais explícita.

Portanto, a conclusão sustentada é **base de nível 2 evidenciada, com inconsistências semânticas**. A presença de anotações para cinco verbos não equivale a uma validação completa de seus contratos.

### 4.4 Nível 3: hipermídia orientando as próximas interações

No nível 3, as representações também ajudam o cliente a descobrir por onde continuar. O cliente interpreta relações e controles recebidos, em vez de depender exclusivamente de regras fixas para montar todas as URLs e selecionar todas as ações.

A sigla HATEOAS significa *Hypermedia As The Engine Of Application State*. O estado da navegação evolui conforme o cliente escolhe opções oferecidas pelo servidor. Ele ainda precisa compreender os tipos de mídia, as relações e os significados do domínio; hipermídia não elimina todo conhecimento prévio. [Fonte: Roy Fielding, explicação sobre APIs orientadas por hipermídia](https://roy.gbiv.com/untangled/2008/rest-apis-must-be-hypertext-driven).

**Evidência real em [PersonService]:**

```java
dto.add(linkTo(methodOn(PersonController.class)
        .findById(dto.getId())).withSelfRel().withType("GET"));
```

O helper também acrescenta `findAll`, `create`, `update`, `disable` e `delete`. Os DTOs herdam `RepresentationModel`. As listagens usam `PagedModel` e um assembler de paginação. Há, portanto, trabalho de hipermídia efetivamente implementado; não se trata apenas da dependência `spring-hateoas` no `pom.xml`.

Um cliente poderia começar por uma coleção, obter o link `self` de uma pessoa e consultar o endereço recebido. Uma página poderia oferecer `next`, quando houver uma próxima página. Essas possibilidades dependem da serialização e da correção dos links; não foram demonstradas por chamadas HTTP nesta revisão.

**Por que a implementação permanece parcial:** a busca por nome entrega ao assembler uma base de navegação da listagem sem filtro; a direção de ordenação é montada de forma incompatível com o parâmetro público; a listagem de livros mapeia o objeto errado e não acrescenta os links de cada DTO; e verbos são escritos em `type`, que não descreve o método HTTP de uma ação. Também não foi identificado um controle hipermídia que permita descobrir a busca por nome e seus parâmetros.

Não é obrigatório adotar uma biblioteca específica nem ter um frontend neste repositório para oferecer hipermídia. Também não é obrigatório usar HAL-FORMS para alcançar o nível 3. O problema observado é a consistência e a descrição dos controles oferecidos. A seção seguinte detalha os pontos que ainda precisam de implementação ou comprovação.

### 4.5 Avaliação sustentada pelas evidências

| Nível | Evidência no projeto | Conclusão desta revisão |
| --- | --- | --- |
| 0 — transporte | Não há endpoint único de RPC por comando identificado. | Usado como comparação didática; não é uma descrição adequada da interface atual. |
| 1 — recursos | Coleções distintas e membros com `/{id}`. | Conceitos implementados na interface. |
| 2 — HTTP | GET/POST/PUT/PATCH/DELETE, negociação e caminhos explícitos de status. | Base evidenciada, com limitações no alvo do PUT e em respostas/erros. |
| 3 — hipermídia | DTOs com links, relações e modelos paginados. | Implementação parcial e inconsistente; navegação completa não comprovada. |

Esta avaliação descreve a versão local revisada. Ela não certifica uma implantação, não considera testes como aprovados e não supõe funcionalidades de outras etapas do curso.

## 5. HATEOAS: implementação e limitações

### 5.1 O que cada tipo faz

| Tipo ou mecanismo | Uso encontrado |
| --- | --- |
| `RepresentationModel<PersonDTO>` e `RepresentationModel<BookDTO>` | Permitem que o DTO contenha links além dos dados. |
| `linkTo` e `methodOn` | Constroem referências a partir dos mapeamentos dos controllers e de argumentos. |
| `Link` | Representa o destino, a relação e possíveis metadados do link. |
| `EntityModel<DTO>` | Envolve um item no modelo de representação usado pelo assembler. |
| `PagedModel<EntityModel<DTO>>` | Envolve a página, com conteúdo, metadados e links de navegação. |
| `PagedResourcesAssembler` | Transforma `Page` em modelo paginado e acrescenta relações de navegação quando aplicáveis. |
| `@Relation(collectionRelation = "people")` | Define o nome de relação de coleção de `PersonDTO`. |
| `@Relation(collectionRelation = "book")` | Define o nome de relação de coleção de `BookDTO`, no singular. |

`methodOn` registra uma referência ao método para construção do link; isso não executa a operação de negócio. Acrescentar um link para DELETE não exclui o registro. Os nomes de `@Relation` também não criam novas rotas.

É útil distinguir três coisas: **URI** é o endereço de destino; **relação** é o significado da conexão; **controle de ação** descreve como realizar uma interação. Um link chamado `update` fornece uma conexão, mas o cliente ainda precisa saber o método, o formato do corpo e os campos aceitos para atualizar.

### 5.2 Inventário dos links dos recursos individuais

Os helpers privados `addHateoasLinks` produzem os seguintes links. A coluna de verbo registra a intenção encontrada nos valores de `withType`; a ressalva semântica está na seção 5.3.

| Relação | Destino de pessoa | Destino de livro | Verbo pretendido pelo autor |
| --- | --- | --- | --- |
| `self` | `/api/person/v1/{id}` | `/api/book/v1/{id}` | GET |
| `findAll` | `/api/person/v1?page=1&size=12&direction=asc` | `/api/book/v1?page=1&size=12&direction=asc` | GET |
| `create` | `/api/person/v1` | `/api/book/v1` | POST |
| `update` | `/api/person/v1` | `/api/book/v1` | PUT |
| `disable` | `/api/person/v1/{id}` | Não existe. | PATCH |
| `delete` | `/api/person/v1/{id}` | `/api/book/v1/{id}` | DELETE |

Os destinos mostram caminhos e valores usados no código, sem fixar host, ordem dos parâmetros ou codificação da URI serializada. O link `findAll` usa argumentos fixos `findAll(1, 12, "asc")`: começa na **segunda página** e não preserva a página, o tamanho nem a direção da navegação atual.

Para pessoas, o helper é chamado na consulta individual, criação, atualização, desativação e conversão dos itens das duas consultas paginadas. Para livros, ele é chamado na consulta individual, criação e atualização; **não é chamado no caminho atual da listagem**. DELETE devolve corpo vazio, portanto não entrega um DTO com esses links.

As relações `findAll`, `create`, `update`, `disable` e `delete` são vocabulário escolhido pelo projeto. O significado para um cliente precisa ser definido; não se deve presumir que qualquer cliente genérico o conheça. `self` e as relações usuais de paginação já fazem parte do vocabulário comum de Web Linking.

### 5.3 `withType("GET")` não declara o método da ação

Este é um ponto central para o estudo. Os helpers usam `.withType("GET")`, `.withType("POST")` e assim por diante. Porém, o atributo `type` de um link é uma indicação de **tipo de mídia** do destino, como `application/json`, e não um campo padronizado para o método HTTP. [Fonte: RFC 8288, atributos do destino](https://www.rfc-editor.org/rfc/rfc8288.html#section-3.4.1).

Consequentemente, um cliente que entenda Web Linking não pode interpretar `type: "DELETE"` como um controle padronizado para excluir o recurso. Esse valor também não muda o mapeamento do controller, não realiza a chamada e não concede autorização.

**Melhoria recomendada:** descrever ações por controles com semântica reconhecida. Spring HATEOAS possui affordances para associar operações, entradas e saídas aos links; um formato como HAL-FORMS pode representar esses controles. É uma alternativa de evolução, não um requisito de biblioteca nem uma capacidade já implementada aqui. [Fonte: Spring HATEOAS 2.4, affordances](https://docs.spring.io/spring-hateoas/docs/2.4.0/reference/html/#fundamentals.affordances).

Uma relação de consulta e uma relação de exclusão podem ter a mesma URI. O que diferencia as interações é a semântica do controle e o método da requisição. Apenas acrescentar diferentes nomes de relação e strings de verbos não documenta os corpos necessários para POST e PUT.

### 5.4 Paginação: `self` da página e links dos itens

Há dois escopos diferentes de links. O `self` de um DTO individual aponta para aquela pessoa ou livro. O `self` do `PagedModel` deve apontar para a consulta da página representada. Relações como `first`, `prev`, `next` e `last` permitem continuar a consulta; sua presença depende de haver navegação aplicável e da configuração do assembler.

Em `PersonService.findAll`, cada entidade da página é convertida corretamente, recebe os links do helper e é enviada ao assembler. Isso é uma implementação concreta de preparação de hipermídia para a coleção.

Entretanto, os dois serviços montam o link de página desta maneira:

```java
.findAll(pageable.getPageNumber(), pageable.getPageSize(),
        String.valueOf(pageable.getSort()))
```

`String.valueOf(pageable.getSort())` representa a ordenação, por exemplo `firstName: DESC`, em vez do valor público `desc`. O controller só escolhe DESC quando recebe exatamente `desc`, sem diferenciar caixa. Assim, uma página ordenada de forma descendente pode anunciar um `self` que, ao ser seguido, passa a selecionar ASC. A mesma incompatibilidade alcança a base fornecida para os demais links de paginação.

Os controllers também não interpretam um eventual parâmetro `sort` produzido pela infraestrutura de paginação: eles sempre montam a ordenação a partir de `direction`. A preservação da ordem precisa ser corrigida e depois verificada seguindo os links realmente serializados.

### 5.5 Busca por nome: navegação perde o filtro

`PersonService.findByName` usa `repository.findPeopleByName`, converte cada pessoa e acrescenta seus links. Entretanto, o link fornecido a `assembler.toModel` referencia `PersonController.findAll`, e não `findByName`:

```java
WebMvcLinkBuilder.methodOn(PersonController.class)
        .findAll(pageable.getPageNumber(), pageable.getPageSize(),
                String.valueOf(pageable.getSort()))
```

A página com resultado filtrado recebe uma referência à listagem geral. A base não contém `/findPeopleByName/{firstName}`. Seguir o `self` anunciado deixa de representar a consulta original; os links de navegação derivados dessa base também deixam de expressar a busca filtrada.

Esse defeito afeta diretamente HATEOAS: o cliente que segue as opções recebidas pode mudar de consulta involuntariamente. A melhoria é preservar a URI da busca, o nome, o tamanho da página e a direção em todos os links. Além disso, nenhum helper atual acrescenta um link ou template para descobrir a própria busca por nome a partir de uma representação de pessoa ou coleção.

### 5.6 Listagem de livros: conversão e links incompletos

Em [BookService], a variável `book` contém a página inteira, e `book1` é o livro individual recebido pelo mapeamento. O código atual é:

```java
var book = repository.findAll(pageable);

var bookWithLinks = book.map(book1 -> {
    var dto = parseObject(book, BookDTO.class);
    return dto;
});
```

A origem de `parseObject` é `book`, a página, em vez de `book1`, a entidade. Além disso, o bloco não chama `addHateoasLinks(dto)`. O nome `bookWithLinks` não garante que cada item tenha recebido links.

É possível identificar estaticamente a origem errada da conversão e a ausência da chamada ao helper. Não foi executado o Dozer para determinar se, nesse caminho, ele lança uma exceção ou devolve DTOs sem os dados esperados. Por isso, a documentação não promete uma página de livros funcional nem inventa o corpo que seria devolvido.

### 5.7 Ações, estado e descoberta

`PersonService.addHateoasLinks` oferece `disable` sem verificar `enabled`. Após desativar, o DTO continua recebendo esse link. Isso pode ser uma operação permitida e idempotente; a repetição do link não é, sozinha, prova de violação de HATEOAS. Como evolução didática, os controles poderiam refletir quais transições são úteis e permitidas em cada estado.

Uma política futura poderia apresentar desativação apenas para cadastros ativos. Se houvesse reativação, seria necessário implementar e documentar essa operação antes de anunciá-la. Hoje, não existe relação `enable`, endpoint de reativação nem associação com papéis de usuário.

Também não foi encontrado um recurso de entrada que conecte as coleções de pessoas e livros. Ter uma raiz específica em `/` não é obrigatório: uma coleção pode ser o endereço inicial conhecido. Porém, para navegar entre as duas coleções e descobrir a busca, seriam necessários controles ou templates que ainda não aparecem nas representações montadas pelo projeto.

### 5.8 Hipermídia, HAL e OpenAPI têm papéis distintos

HATEOAS é a propriedade arquitetural da interação. Spring HATEOAS é uma biblioteca. HAL é um formato de representação de links e conteúdo embutido; não é sinônimo de REST nem o único formato possível.

O código declara `application/json`, `application/xml` e `application/yaml`; não há configuração explícita de um contrato HAL-FORMS. `RepresentationModel`, `PagedModel` e `@Relation` são evidências dos modelos utilizados, mas não constituem uma captura do JSON HTTP. Não se deve afirmar como comprovado um corpo exato com `_links`, `_embedded.people`, `_embedded.book` e `page` sem verificar os conversores e o resultado em execução.

OpenAPI descreve contratos para desenvolvimento e integração. Uma interface Swagger que lista rotas não substitui links e controles presentes na representação recebida durante o uso da API. As duas abordagens podem coexistir; o documento OpenAPI precisa acompanhar os modelos paginados e os status realmente definidos.

## 6. Exemplos para estudar o contrato atual

Os comandos abaixo são exemplos para uso posterior em um ambiente de estudos com banco e aplicação disponíveis. Não foram executados para produzir este guia. A porta 8080 é a esperada sem sobrescrita; os testes configuram 8888. Os IDs são ilustrativos: substitua-os pelos IDs devolvidos ao criar os registros. POST, PUT, PATCH e DELETE modificam dados.

### 6.1 Consultas, paginação e filtro

```bash
API_BASE='http://localhost:8080'
PERSON_ID=10
BOOK_ID=20

# Primeira página, com a ordenação explicitada.
curl -i "$API_BASE/api/person/v1?page=0&size=12&direction=asc" \
  -H 'Accept: application/json'

# Busca por trecho de nome; os links retornados têm a limitação da seção 5.5.
curl -i "$API_BASE/api/person/v1/findPeopleByName/Ana?page=0&size=12&direction=asc" \
  -H 'Accept: application/json'

# Consulta individual de pessoa.
curl -i "$API_BASE/api/person/v1/$PERSON_ID" \
  -H 'Accept: application/json'

# Página de livros: caminho atual possui o defeito da seção 5.6.
curl -i "$API_BASE/api/book/v1?page=0&size=12&direction=desc" \
  -H 'Accept: application/json'

# Consulta individual de livro.
curl -i "$API_BASE/api/book/v1/$BOOK_ID" \
  -H 'Accept: application/json'
```

A busca é por `firstName`, não pelo nome completo. Se o trecho tiver espaços ou caracteres especiais, a informação precisa ser codificada adequadamente no segmento da URI. A rota hipotética `?firstName=Ana` mencionada na seção 2.2 não deve ser usada como se o filtro já estivesse implementado.

### 6.2 Criar, atualizar e desativar uma pessoa

```bash
# Criar sem enviar id; enabled é explícito, pois o serviço não o inicializa.
curl -i -X POST "$API_BASE/api/person/v1" \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json' \
  -d '{"firstName":"Ana","lastName":"Silva","address":"Belo Horizonte","gender":"Female","enabled":true}'

# Após o POST, atribua a PERSON_ID o ID realmente devolvido.
# PUT atual usa ID no corpo e mantém enabled como estava no banco.
curl -i -X PUT "$API_BASE/api/person/v1" \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json' \
  -d "{\"id\":$PERSON_ID,\"firstName\":\"Ana\",\"lastName\":\"Souza\",\"address\":\"Diamantina\",\"gender\":\"Female\"}"

# Desativar: operação fixa, sem documento de patch.
curl -i -X PATCH "$API_BASE/api/person/v1/$PERSON_ID" \
  -H 'Accept: application/json'

# Consultar novamente para verificar o estado persistido.
curl -i "$API_BASE/api/person/v1/$PERSON_ID" \
  -H 'Accept: application/json'
```

No caminho de desativação, o service verifica a existência, executa o UPDATE JPQL, lê novamente e monta o DTO com links. `@Transactional` agrupa a operação e `@Modifying(clearAutomatically = true)` limpa o contexto após o update, evitando reutilizar a entidade carregada com o valor anterior. As consultas comuns continuam incluindo pessoas desativadas.

### 6.3 Criar livro, solicitar outro formato e excluir

```bash
curl -i -X POST "$API_BASE/api/book/v1" \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json' \
  -d '{"author":"Autora Exemplo","title":"Estudando Spring","price":59.90,"launchDate":"2026-01-15T10:00:00"}'

# Solicitar uma representação XML da pessoa.
curl -i "$API_BASE/api/person/v1/$PERSON_ID" \
  -H 'Accept: application/xml'

# Após atribuir a BOOK_ID o ID realmente devolvido, excluir o livro.
curl -i -X DELETE "$API_BASE/api/book/v1/$BOOK_ID"

# Excluir a pessoa: desativação e exclusão física são operações distintas.
curl -i -X DELETE "$API_BASE/api/person/v1/$PERSON_ID"
```

O formato da data é um exemplo de entrada para o tipo declarado. Ele não demonstra a configuração de todos os conversores em execução. A dependência XML está presente; YAML permanece incompleto. Nenhum desses exemplos envia `Authorization`, pois não há autenticação implementada.

### 6.4 Como observar hipermídia durante o estudo

Os cURLs anteriores mostram o contrato conhecido pelo desenvolvedor. Para estudar o uso de hipermídia, o próximo passo é inspecionar uma resposta real, reconhecer uma relação e usar o destino recebido:

1. Consulte uma página de pessoas e confira seu `Content-Type`, conteúdo, metadados e links efetivos.
2. Localize o `self` de um item; use esse endereço para consultar a pessoa, sem concatenar o ID a um caminho fixo.
3. Localize `next` na página, se houver; siga o endereço e confira se página, direção e filtro foram preservados.
4. Repita a observação em uma busca por nome. O defeito documentado faz a base dos links apontar para a listagem geral.
5. Compare a representação de uma pessoa antes e depois da desativação: o helper atual acrescenta `disable` nos dois estados.

Esses passos são um roteiro de verificação futura, não resultados obtidos nesta revisão. Para ações de escrita, não interprete `type` como método HTTP: a limitação de descrição das ações exige conhecer o contrato atual. Um cliente de hipermídia precisa de controles e semântica adequados para descobrir como enviar cada alteração.

## 7. Estado atual e melhorias recomendadas

### 7.1 Implementado, parcial e proposto

| Tema | Estado observado no código | Melhoria recomendada, ainda não aplicada |
| --- | --- | --- |
| Identidade dos recursos | Coleções e membros de pessoas/livros têm rotas próprias. | Manter identidades estáveis e documentar mudanças de contrato. |
| Operações HTTP | Há consultas, salvamento, atualização, desativação de pessoa e exclusão. | Alinhar o alvo do PUT ao membro atualizado e definir a semântica de substituição/alteração parcial. |
| Respostas e erros | Há 200/204 e handlers para 400/404/500; livro ausente na consulta cai em 500. | Uniformizar recurso ausente como 404 e validar parâmetros/campos antes da persistência. |
| Criação | POST chama `save` e retorna 200; ID de entrada não é rejeitado ou limpo. | Definir regras para ID, retornar 201 e informar o recurso criado por `Location`. |
| Página de pessoas | Conversão e preparação de links dos itens existem; links de página têm inconsistência na direção. | Preservar `direction` e os demais parâmetros ao gerar os destinos. |
| Busca por nome | Consulta paginada implementada; base dos links aponta para listagem sem filtro. | Preservar a busca nos links e oferecer um controle/template para descobri-la. |
| Página de livros | Modelo paginado existe; conversão usa a página como origem e omite o helper dos itens. | Converter cada `Book` e acrescentar os links correspondentes. |
| Links individuais | Os helpers acrescentam relações; `findAll` fixa a segunda página. | Definir a intenção do retorno à coleção e evitar parâmetros arbitrários de navegação. |
| Ações hipermídia | Verbos estão indevidamente em `type`; não há affordances identificadas. | Definir controles de ação com método, formato e entradas, em um media type apropriado. |
| Relações de domínio | Pessoas e livros são independentes. | Criar empréstimos ou outras relações apenas quando houver requisito de domínio; isso não é condição para o nível 3. |
| Formatos | JSON/XML têm infraestrutura declarada; conversor YAML não aparece registrado. | Completar e verificar a negociação, a serialização de datas e a representação dos links em cada formato anunciado. |
| OpenAPI | Há interfaces anotadas; schemas e alguns status estão desatualizados. | Descrever o modelo paginado, erros e respostas efetivamente implementados. |
| Estado e controles | `disable` é oferecido independentemente de `enabled`. | Definir quais ações fazem sentido em cada estado; anunciar somente operações realmente existentes. |

### 7.2 Problemas de configuração que limitam a comprovação

Alguns problemas anteriores ao próprio estudo de hipermídia permanecem visíveis. Eles foram registrados, sem aplicar correções:

- **Mapeamento de livro:** [Book] usa `@Temporal(TIMESTAMP)` em `Double price`. A anotação não se destina a esse tipo e pode impedir a inicialização da persistência. Também há diferenças de tipos, comprimentos e nulabilidade entre a entidade e a [migration V3][V3]. `ddl-auto: none` não concilia o esquema automaticamente.
- **CORS:** [WebConfig] tem um placeholder `@Value` sem fechamento e usa `split("")`, separando caracteres. O YAML de testes também coloca as origens em um caminho diferente do esperado pelo Java. Não é possível afirmar que as origens pretendidas estejam corretamente liberadas. CORS controla acesso entre origens no navegador; não implementa autenticação.
- **Springdoc:** [OpenApiConfig] cria um `OpenAPI` em método sem `@Bean`; os YAMLs usam `sping-doc` em vez de `springdoc`. O título pretendido cita Java 17, embora o build declare 21. Não se deve pressupor que essas personalizações estejam ativas.
- **Teste com banco:** [AbstractIntegrationTest] registra `spring:datasource.*`, com dois-pontos, em vez de `spring.datasource.*`. Isso compromete a configuração pretendida do datasource do container.
- **Pessoa na criação:** a [migration V5][V5] estabelece padrão SQL para `enabled`, mas o campo Java não é inicializado pelo service. O padrão SQL não garante o valor de um campo nulo enviado à persistência. Os exemplos fornecem `enabled` explicitamente.

Detalhes adicionais de build, banco, Docker e configurações estão no levantamento histórico de [AGENTS.md](AGENTS.md). Nenhuma senha local foi reproduzida nos exemplos deste guia.

### 7.3 Ordem sugerida para uma evolução futura

1. **Conseguir observar uma execução confiável:** resolver os problemas de inicialização e infraestrutura de testes que impedirem chamadas reais.
2. **Consolidar o contrato HTTP:** alinhar o PUT, os erros, a validação de entrada e as respostas de criação; atualizar o OpenAPI junto dessas decisões.
3. **Corrigir a navegação existente:** ajustar os itens de livros, a base da busca por nome, a direção e os destinos de retorno às coleções.
4. **Descrever controles de hipermídia:** definir relações, descoberta de consultas e ações com suas entradas; escolher o formato que expresse essas decisões.
5. **Comprovar o contrato por navegação:** testar um cliente seguindo relações recebidas, inclusive páginas filtradas e descendentes, e não apenas chamando URLs fixas.

Essa sequência é uma recomendação para trabalhos futuros. A tarefa de documentação não aplicou essas mudanças.

## 8. O que os testes permitem afirmar

Os arquivos de teste foram lidos como evidência de intenção e cobertura existente. Nenhuma suíte foi executada nesta revisão.

| Arquivo | Evidência encontrada | Limite da conclusão |
| --- | --- | --- |
| [PersonServiceTest] | Testa conversões e alguns caminhos de pessoa; inspeciona relações e destinos. | Usa `assertNotNull` sobre o booleano de `anyMatch`: tanto `true` quanto `false` passam por essa asserção. Alguns checks de DELETE procuram `update`. O teste `findAll` está vazio. |
| [PersonControllerTest] | Faz chamadas HTTP a rotas fixas e verifica alguns dados/status. | Ainda desserializa a listagem como `List<PersonDTO>`, embora o retorno atual seja paginado. Ignora propriedades desconhecidas e não demonstra navegação por relações. |
| [BookServiceTest] | Contém cenários escritos como referência. | Está comentado; não comprova a página de livros nem seus links. |
| [SwaggerIntegrationTest] | Pretende verificar a página Swagger. | Uma interface Swagger acessível não comprova HATEOAS. |
| [AbstractIntegrationTest] | Pretende fornecer MySQL via Testcontainers. | As propriedades do datasource têm nomes inconsistentes; inicialização não verificada. |

O teste HTTP de pessoas também reinicializa `person` antes de cada método, apesar da tentativa de compartilhar o ID entre testes ordenados, e não preenche o objeto antes do POST. A simples presença desses cenários não equivale a uma sequência CRUD validada.

Há ainda arquivos Java de referência em `src/main/resources/db/migration`, fora do source set de testes Maven. Sua presença não acrescenta testes executados à suíte padrão.

Para comprovar a evolução da hipermídia em uma tarefa futura, verificações úteis seriam: seguir o `self` devolvido; percorrer `next` preservando nome e direção; distinguir links da página e dos itens; verificar dados e links dos livros; e exercitar as ações conforme o formato de controles escolhido. Também seria necessário conferir os cabeçalhos e corpos reais para cada media type anunciado.

Esses cenários de contrato ainda não estão demonstrados pelos testes examinados. A ausência de um cliente de exemplo não invalida automaticamente uma API de nível 3, mas aqui falta evidência de navegação bem-sucedida para complementar a implementação parcial encontrada.

## 9. Roteiro de estudo e referências

Para acompanhar uma funcionalidade concreta:

1. Leia [PersonController] e identifique a URI, o método, a origem dos parâmetros e o retorno.
2. Acompanhe `PersonService.findById` até o repository e compare o tratamento de ausência com `BookService.findById`.
3. Compare [Person], [PersonDTO] e [ObjectMapper], separando persistência de representação HTTP.
4. Siga `addHateoasLinks`, distinguindo `rel`, `href` e o uso inadequado de `type` para verbos.
5. Acompanhe `PersonService.findAll` e `findByName`, identificando o conteúdo da página, seus metadados e a origem dos links.
6. Leia `BookService.findAll` e localize a diferença entre a página `book` e o item `book1`.
7. Compare as anotações OpenAPI com os retornos e handlers, sem tratar documentação declarativa como execução.
8. Use os critérios dos quatro níveis para justificar cada conclusão com evidência do contrato.

Fontes conceituais consultadas, além do próprio código:

| Referência | Uso neste guia |
| --- | --- |
| [Roy Fielding — tese, capítulo 5](https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm) | Restrições arquiteturais de REST e interface uniforme. |
| [Leonard Richardson — The Maturity Heuristic](https://www.crummy.com/writing/speaking/2008-QCon/act3.html) | Origem dos níveis de recursos, HTTP e hipermídia. |
| [Roy Fielding — REST APIs must be hypertext-driven](https://roy.gbiv.com/untangled/2008/rest-apis-must-be-hypertext-driven) | Transições orientadas pelas representações e pelo significado dos controles. |
| [RFC 9110 — HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html) | Propriedades de métodos, semântica e status HTTP. |
| [RFC 5789 — PATCH Method for HTTP](https://www.rfc-editor.org/rfc/rfc5789.html) | Alteração por PATCH e discussão de idempotência. |
| [RFC 8288 — Web Linking](https://www.rfc-editor.org/rfc/rfc8288.html) | Relações e significado do atributo `type` de links. |
| [Spring HATEOAS 2.4 — documentação oficial](https://docs.spring.io/spring-hateoas/docs/2.4.0/reference/html/) | Modelos de representação, links e affordances. |

O comportamento de paginação também foi conferido por leitura do código-fonte de `PagedResourcesAssembler` do Spring Data Commons 3.4.0 disponível no cache Maven local. Essa consulta foi estática; não envolveu execução da aplicação nem atualização de dependências.

[PersonController]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/controllers/PersonController.java
[BookController]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/controllers/BookController.java
[TestLogController]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/controllers/TestLogController.java
[PersonControllerDoc]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/controllers/docs/PersonControllerDoc.java
[BookControllerDoc]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/controllers/docs/BookControllerDoc.java
[PersonService]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/services/PersonService.java
[BookService]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/services/BookService.java
[PersonDTO]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/data/dto/PersonDTO.java
[BookDTO]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/data/dto/BookDTO.java
[PersonRepository]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/repository/PersonRepository.java
[BookRepository]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/repository/BookRepository.java
[Person]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/model/Person.java
[Book]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/model/Book.java
[ObjectMapper]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/mapper/ObjectMapper.java
[CustomEntityResponseHandler]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/exception/handler/CustomEntityResponseHandler.java
[ExceptionResponse]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/exception/ExceptionResponse.java
[WebConfig]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/config/WebConfig.java
[OpenApiConfig]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/config/OpenApiConfig.java
[YamlJackson2HttpMessageConverter]: src/main/java/br/com/TiagoSecundo/rest_with_spring_boot/serialization/config/YamlJackson2HttpMessageConverter.java
[V3]: src/main/resources/db/migration/V3__Create_Table_Books.sql
[V5]: src/main/resources/db/migration/V5__Alter_Table_Person.sql
[PersonServiceTest]: src/test/java/br/com/TiagoSecundo/rest_with_spring_boot/services/PersonServiceTest.java
[PersonControllerTest]: src/test/java/br/com/TiagoSecundo/rest_with_spring_boot/integrationtests/controllers/withjson/PersonControllerTest.java
[BookServiceTest]: src/test/java/br/com/TiagoSecundo/rest_with_spring_boot/services/BookServiceTest.java
[SwaggerIntegrationTest]: src/test/java/br/com/TiagoSecundo/rest_with_spring_boot/integrationtests/swagger/SwaggerIntegrationTest.java
[AbstractIntegrationTest]: src/test/java/br/com/TiagoSecundo/rest_with_spring_boot/integrationtests/testcontainer/AbstractIntegrationTest.java

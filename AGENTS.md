# API de biblioteca — documentação do projeto

Este projeto é uma API de estudos baseada em um curso, voltada ao aprendizado de Java, Spring Boot e desenvolvimento de serviços REST. O domínio implementado contém cadastros de pessoas e livros. Ainda não existem empréstimos, devoluções, reservas, exemplares ou relacionamento entre pessoas e livros.

Esta documentação descreve os arquivos presentes no diretório de trabalho em 13/10/2026, incluindo alterações locais ainda não commitadas. A análise foi estática: aplicação, testes, containers e migrations não foram executados para produzir este documento. Os exemplos representam o contrato identificado no código e dependem da resolução dos problemas de configuração e mapeamento descritos adiante para funcionar integralmente.

**Revisão complementar de 19/10/2026:** o [guia de REST, Richardson e HATEOAS](README.md) documenta o contrato mais recente, incluindo paginação e busca por nome. As descrições originais abaixo devem ser lidas considerando a atualização da seção 22.

## 1. Orientações para manutenção e uso por agentes

- Usar este documento como referência do estado observado, conferindo o código antes de alterações futuras.
- Em tarefas exclusivamente de documentação, preservar código, configurações, testes e migrations.
- Preservar alterações locais preexistentes; não desfazer trabalho do autor.
- Manter a documentação em português e os nomes de classes, propriedades e rotas conforme o código.
- Distinguir funcionalidades implementadas, intenções de configuração, exemplos e possíveis evoluções.
- Não tratar os problemas registrados aqui como autorização para corrigi-los automaticamente.
- Não reproduzir senhas locais em novos exemplos; usar variáveis de ambiente ou placeholders.
- Ao alterar futuramente contratos, entidades ou configurações, atualizar as seções correspondentes deste documento.

## 2. Tecnologias e dependências

Fonte principal: [pom.xml](pom.xml).

| Tecnologia | Versão/configuração declarada | Papel no projeto |
| --- | --- | --- |
| Java | 21 | Linguagem e versão alvo do build |
| Spring Boot | 3.4.0 | Inicialização, autoconfiguração e gerenciamento de dependências |
| Spring Web | `spring-boot-starter-web` | Spring MVC, controllers HTTP, conversores e servidor embarcado |
| Spring Data JPA | `spring-boot-starter-data-jpa` | Repositórios e integração com a persistência JPA/Hibernate |
| Spring HATEOAS | `spring-hateoas` | Representações com links para operações da API |
| Springdoc OpenAPI | 2.7.0 | Geração do contrato OpenAPI e interface Swagger UI |
| Jackson XML | `jackson-dataformat-xml` | Leitura e escrita de XML |
| Jackson YAML | `jackson-dataformat-yaml` | Base para o conversor YAML personalizado |
| MySQL Connector/J | Gerenciado pelo Boot, escopo `runtime` | Driver JDBC da aplicação |
| Flyway | `flyway-core` e `flyway-mysql` | Versionamento e execução de migrations no MySQL |
| Dozer | 7.0.0 | Conversão entre entidades e DTOs |
| DevTools | `runtime`, opcional | Recursos de desenvolvimento, como reinicialização ao mudar o classpath |
| Spring Boot Test | Escopo `test` | Infraestrutura de testes, JUnit e Mockito |
| Testcontainers MySQL | 1.20.4 | Banco MySQL em container para integração |
| Rest Assured | 6.0.0 | Requisições e asserções HTTP nos testes |
| Docker | Imagem `eclipse-temurin:21` | Execução do JAR em container |

As dependências sem versão explícita usam o gerenciamento herdado do Spring Boot. O plugin Maven do Flyway possui uma dependência própria de MySQL Connector/J 9.1.0; ela não equivale a fixar a versão do driver de runtime da aplicação.

Coordenadas Maven: `br.com.TiagoSecundo:rest-with-spring-boot:0.0.1-SNAPSHOT`. Não há empacotamento explícito diferente do padrão JAR. O plugin `spring-boot-maven-plugin` permite executar e empacotar a aplicação com suas dependências.

Existe `.mvn/wrapper/maven-wrapper.properties`, que declara wrapper 3.3.4 e distribuição Maven 3.9.14. Os scripts `mvnw` e `mvnw.cmd` não estão presentes no diretório analisado; os comandos deste documento usam Maven instalado, por meio de `mvn`.

## 3. Organização do projeto

O pacote Java principal é `br.com.TiagoSecundo.rest_with_spring_boot`.

```text
.
├── AGENTS.md
├── pom.xml
├── Dockerfile
├── .gitignore
├── .mvn/wrapper/maven-wrapper.properties
└── src
    ├── main
    │   ├── java/br/com/TiagoSecundo/rest_with_spring_boot
    │   │   ├── Startup.java
    │   │   ├── config/                 # Web MVC, CORS e OpenAPI
    │   │   ├── controllers/            # Endpoints HTTP
    │   │   │   └── docs/               # Interfaces com anotações OpenAPI
    │   │   ├── data/dto/               # Objetos de entrada/saída
    │   │   ├── exception/              # Exceções e corpo de erro
    │   │   │   └── handler/            # Tratamento global
    │   │   ├── mapper/                 # Conversão com Dozer
    │   │   ├── model/                  # Entidades JPA
    │   │   ├── repository/             # Acesso ao banco
    │   │   ├── serialization/config/   # Conversor YAML
    │   │   └── services/               # Operações e regras
    │   └── resources
    │       ├── application.yml
    │       └── db/migration/           # SQL V1–V5 e dois arquivos Java deslocados
    └── test
        ├── java/br/com/TiagoSecundo/rest_with_spring_boot
        │   ├── config/                 # Constantes dos testes HTTP
        │   ├── services/               # Testes de serviços
        │   ├── unittest/mapper/        # Testes Dozer e fábricas de dados
        │   └── integrationtests/       # HTTP, Swagger, DTO e Testcontainers
        └── resources/application.yml
```

`target/` é saída gerada de build e está ignorado pelo Git. O `.gitignore` também cobre arquivos de IDE, classes compiladas, arquivos JAR/WAR/EAR, `node_modules`, chaves com extensões `.pem`/`.ppk` e outros artefatos. A entrada `node_modules` não significa que exista frontend Node no projeto.

Não foram encontrados Docker Compose, `.dockerignore`, pipeline de CI, arquivos de perfis `application-dev/prod.yml`, frontend ou arquivo de licença na raiz analisada.

## 4. Arquitetura, padrões e fluxo de uma requisição

O projeto utiliza arquitetura em camadas:

```text
Cliente HTTP
    ↓ requisição / desserialização
Controller → Service → Repository → JPA/Hibernate → MySQL
                 ↓
          Entidade ↔ Dozer ↔ DTO + links HATEOAS
                 ↓
         serialização da resposta HTTP

Exceções → tratamento global → resposta de erro
```

| Camada | Responsabilidade | Exemplos |
| --- | --- | --- |
| Controller | Mapear URI, método HTTP, corpo, formato e resposta | `PersonController`, `BookController` |
| Service | Coordenar busca, criação, atualização, exclusão e conversão | `PersonService`, `BookService` |
| Repository | Acessar entidades persistidas | `PersonRepository`, `BookRepository` |
| Model | Mapear objetos Java para tabelas | `Person`, `Book` |
| DTO | Definir os dados transportados na API | `PersonDTO`, `BookDTO` |
| Mapper | Converter entidades e DTOs | `mapper.ObjectMapper` |
| Configuração | Personalizar infraestrutura | `WebConfig`, `OpenApiConfig` |
| Tratamento de erros | Traduzir exceções para HTTP | `CustomEntityResponseHandler` |

Conceitos identificados:

- **Inversão de controle e injeção de dependências:** o Spring cria componentes e injeta services/repositories por campos com `@Autowired`.
- **Repository:** interfaces estendem `JpaRepository<Entidade, Long>`, reutilizando operações como `findAll`, `findById`, `save` e `delete`.
- **DTO:** controllers expõem objetos próprios de transporte, separando o contrato HTTP das anotações de persistência.
- **ORM:** JPA descreve o mapeamento; Hibernate realiza a persistência e a interação SQL.
- **CRUD e REST:** recursos são acessados por URIs e verbos HTTP. O versionamento está na URL, com `/v1`.
- **HATEOAS:** respostas incluem links relacionados ao recurso.
- **Separação de responsabilidades:** interfaces `controllers/docs` concentram anotações de documentação; controllers delegam operações aos serviços.
- **Tratamento centralizado de exceções:** um advice atende erros de vários controllers.
- **Migrações versionadas:** mudanças de estrutura e dados iniciais ficam em SQL numerado, em vez de depender da criação automática do Hibernate.

Os serviços também constroem links usando classes dos controllers. Portanto, há um acoplamento explícito entre essas camadas. O projeto não apresenta uma arquitetura hexagonal, CQRS ou implementação completa de DDD.

## 5. Recursos do Spring e anotações

| Recurso/anotação | Uso observado |
| --- | --- |
| `@SpringBootApplication` | `Startup`: habilita autoconfiguração e descoberta de componentes a partir do pacote principal |
| `SpringApplication.run` | Inicia o contexto Spring e a aplicação web |
| `@RestController` | Registra controllers cujos retornos são escritos no corpo da resposta |
| `@RequestMapping` | Define os prefixos de pessoas e livros |
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` | Associam métodos Java às operações HTTP |
| `@PathVariable` | Obtém o identificador da URI |
| `@RequestBody` | Desserializa o corpo em DTO |
| `ResponseEntity` | Permite controlar status e corpo, como `204` no DELETE |
| `@Service` | Registra serviços no contexto Spring |
| `@Repository` | Presente em `BookRepository`; o repositório de pessoas é descoberto pelo Spring Data por sua interface |
| `@Autowired` | Injeta dependências em campos |
| `@Configuration` | Identifica classes de configuração |
| `@Value` | Pretende ler a propriedade CORS; a expressão atual está incompleta |
| `WebMvcConfigurer` | Personaliza CORS e negociação de conteúdo |
| `@ControllerAdvice`, `@ExceptionHandler` | Centralizam tratamento de erros |
| `ResponseEntityExceptionHandler` | Classe base para erros gerados pelo Spring MVC |
| `@ResponseStatus` | Declara status nas exceções; há divergência no caso de objeto nulo |
| `@Query`, `@Param` | Definem JPQL e vinculam o parâmetro da desativação de pessoa |
| `@Modifying(clearAutomatically = true)` | Indica consulta de atualização e limpa o contexto de persistência depois dela |
| `@Transactional` de Jakarta | Delimita a operação de desativação de pessoa |
| `RepresentationModel` | Classe base dos DTOs para carregar links HATEOAS |

As anotações JPA `@Entity`, `@Table`, `@Id`, `@GeneratedValue` e `@Column` pertencem à persistência Jakarta, integrada pelo Spring. As anotações `@Operation`, `@ApiResponse`, `@Schema` e `@Tag` pertencem à documentação OpenAPI.

## 6. Modelo de dados

### 6.1 Pessoas

Fontes: `model/Person.java`, `data/dto/PersonDTO.java` e migrations V1, V2 e V5.

| Campo Java/JSON | Tipo Java | Coluna MySQL | Restrições observadas |
| --- | --- | --- | --- |
| `id` | `Long` | `id BIGINT` | Chave primária, auto incremento |
| `firstName` | `String` | `first_name VARCHAR(80)` | Não nulo |
| `lastName` | `String` | `last_name VARCHAR(80)` | Não nulo |
| `address` | `String` | `address VARCHAR(100)` | Não nulo |
| `gender` | `String` | `gender VARCHAR(8)` | Não nulo; sem enum ou validação de valores |
| `enabled` | `Boolean` | `enabled BIT(1)` | Não nulo; V5 define padrão SQL verdadeiro |

`enabled` representa ativação do cadastro, sem relação com login ou autorização. Não há filtro automático de pessoas desativadas nas consultas.

O padrão SQL de `enabled` não inicializa automaticamente o campo Java. A criação converte o DTO diretamente para entidade; os exemplos enviam `enabled: true` para evitar depender de um valor que o serviço não atribui.

### 6.2 Livros

Fontes: `model/Book.java`, `data/dto/BookDTO.java` e migrations V3 e V4.

| Campo Java/JSON | Tipo Java | Definição JPA | Definição SQL V3 |
| --- | --- | --- | --- |
| `id` | `Long` | ID com `IDENTITY` | `INT(10) AUTO_INCREMENT PRIMARY KEY` |
| `author` | `String` | Não nulo, comprimento 180 | `LONGTEXT`, aceita nulo |
| `title` | `String` | Não nulo, comprimento 250 | `LONGTEXT`, aceita nulo |
| `launchDate` | `LocalDateTime` | `launch_date`, não nulo | `DATETIME(6) NOT NULL` |
| `price` | `Double` | Não nulo; contém `@Temporal(TIMESTAMP)` indevido | `DECIMAL(65,2) NOT NULL` |

Há diferenças entre o mapeamento Java e o esquema SQL. Como `ddl-auto` está em `none`, o Hibernate não cria, atualiza ou valida automaticamente o esquema para conciliá-las. `@Temporal` em `Double` é um uso incompatível com a finalidade da anotação e pode impedir a inicialização da persistência.

`LocalDateTime` não carrega fuso horário. A URL JDBC especificar UTC não transforma esse campo em `Instant` ou `OffsetDateTime`. O preço é `Double` no código, apesar do tipo decimal no banco; não há regras de arredondamento, moeda ou validação de preço negativo. `BigDecimal` seria uma possibilidade de evolução, ainda não implementada.

### 6.3 Características compartilhadas

As entidades e DTOs implementam `Serializable`, possuem getters/setters e implementações de `equals`/`hashCode`. A serialização Java não é o mecanismo responsável pelo JSON HTTP; essa função pertence aos conversores Jackson. Os DTOs também herdam links de `RepresentationModel`, considerados em sua igualdade.

Não existem associações `@OneToMany`, `@ManyToOne` ou tabelas de empréstimos. O autor do livro é uma string, não uma entidade separada. Não há ISBN, quantidade de exemplares, datas de auditoria ou controle otimista com `@Version`.

## 7. Conversão de objetos e formatos HTTP

### 7.1 Dozer

`mapper.ObjectMapper` mantém um mapper estático criado por `DozerBeanMapperBuilder.buildDefault()`:

- `parseObject(origem, ClasseDestino.class)` converte um objeto.
- `parseListObject(lista, ClasseDestino.class)` percorre uma lista e converte cada elemento.

As propriedades equivalentes são mapeadas entre entidade e DTO. Não há arquivo de mapeamento Dozer personalizado. A classe utilitária do projeto não deve ser confundida com `com.fasterxml.jackson.databind.ObjectMapper`, usado para JSON nos testes e na infraestrutura de serialização.

### 7.2 Negociação de conteúdo

Os controllers de pessoas e livros declaram JSON, XML e YAML em `produces`; POST e PUT também os declaram em `consumes`.

| Cabeçalho | Finalidade | Exemplo |
| --- | --- | --- |
| `Content-Type` | Formato do corpo enviado | `application/json` |
| `Accept` | Formato desejado para a resposta | `application/xml` |

`WebConfig` configura JSON como padrão, respeita `Accept` e desativa escolha por query parameter com `favorParameter(false)`. O exemplo com `?mediaType=...` existente ao fim do arquivo está comentado, portanto não faz parte da configuração ativa.

JSON é atendido pela infraestrutura web/Jackson. XML tem dependência de conversão presente. Para YAML existe `YamlJackson2HttpMessageConverter`, que usa `YAMLMapper`, omite propriedades nulas e anuncia `application/yaml`.

**Limitação:** o conversor YAML não aparece registrado como bean nem adicionado aos conversores MVC. Declarar o formato no controller não instala o conversor. Seu construtor é `protected` e também não há configuração explícita de suporte a `LocalDateTime` nesse mapper. O suporte YAML deve ser tratado como incompleto, sem prometer sucesso de leitura/escrita, especialmente para livros.

## 8. Contrato HTTP e rotas

Endereço local esperado, quando a aplicação consegue inicializar sem sobrescrita de porta: `http://localhost:8080`. O arquivo principal não define `server.port`. Nos testes, a porta declarada é `8888`.

Os status abaixo decorrem dos retornos e tratamentos presentes no código; não representam chamadas executadas durante esta documentação. Erros de inicialização, persistência, CORS ou conversão podem impedir o fluxo normal.

### 8.1 Pessoas — `/api/person/v1`

| Método | Rota | Entrada | Sucesso | Comportamento |
| --- | --- | --- | --- | --- |
| GET | `/api/person/v1` | Sem corpo | `200`, lista de `PersonDTO` | Lista todas as pessoas, inclusive desativadas |
| GET | `/api/person/v1/{id}` | ID na URL | `200`, `PersonDTO` | Busca pessoa; inexistente gera `404` |
| POST | `/api/person/v1` | `PersonDTO` no corpo | `200`, `PersonDTO` | Converte e salva pessoa |
| PUT | `/api/person/v1` | `PersonDTO` com `id` no corpo | `200`, `PersonDTO` | Atualiza nome, sobrenome, endereço e gênero; inexistente gera `404` |
| PATCH | `/api/person/v1/{id}` | ID na URL, sem corpo necessário | `200`, `PersonDTO` | Define `enabled=false`; inexistente gera `404` |
| DELETE | `/api/person/v1/{id}` | ID na URL | `204`, sem corpo | Exclui fisicamente; inexistente gera `404` |

O PUT não possui `/{id}` na URL e não copia `enabled` do DTO. O PATCH tem uma operação fixa de desativação, sem aceitar um documento genérico de alterações. Não existe rota de reativação.

### 8.2 Livros — `/api/book/v1`

| Método | Rota | Entrada | Sucesso | Comportamento |
| --- | --- | --- | --- | --- |
| GET | `/api/book/v1` | Sem corpo | `200`, lista de `BookDTO` | Lista todos os livros |
| GET | `/api/book/v1/{id}` | ID na URL | `200`, `BookDTO` | Busca livro; inexistente atualmente gera exceção genérica e `500` |
| POST | `/api/book/v1` | `BookDTO` no corpo | `200`, `BookDTO` | Converte e salva livro |
| PUT | `/api/book/v1` | `BookDTO` com `id` no corpo | `200`, `BookDTO` | Atualiza autor, título, preço e data; inexistente gera `404` |
| DELETE | `/api/book/v1/{id}` | ID na URL | `204`, sem corpo | Exclui fisicamente; inexistente gera `404` |

Não existe PATCH de livros. POST não define `201 Created` nem cabeçalho `Location`. Em ambos os recursos, uma lista vazia é retornada como lista com status `200`, não há código específico para `204` na listagem.

O POST não limpa nem rejeita explicitamente um ID recebido: o objeto é repassado ao `save`. Para criar registros, omitir `id`. Não há paginação, busca textual, ordenação solicitável ou filtros. A ordenação de `findAll()` não é explicitamente definida.

### 8.3 Rota de logs e documentação

| Método | Caminho | Papel |
| --- | --- | --- |
| GET | `/test-log` | Retorna `Test Log` e chama logger em DEBUG, INFO, WARN e ERROR |
| GET | `/swagger-ui/index.html` | Caminho da interface Swagger usado pelo teste de integração |
| GET | `/v3/api-docs` | Caminho padrão esperado do contrato OpenAPI fornecido pelo Springdoc |

`TestLogController` usa `@RestController("/api/test/v1")`. Esse argumento dá nome ao bean; não cria prefixo de rota. O mapeamento efetivo declarado é `/test-log`, e não `/api/test/v1/test-log`.

### 8.4 Exemplos JSON e cURL

Executar após disponibilizar banco e aplicação. Os IDs abaixo são ilustrativos; usar o ID devolvido pelo POST para as operações seguintes. Os comandos POST, PUT, PATCH e DELETE modificam dados.

```bash
API_BASE=http://localhost:8080

# Listar pessoas
curl -i "$API_BASE/api/person/v1" -H 'Accept: application/json'

# Criar pessoa
curl -i -X POST "$API_BASE/api/person/v1" \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json' \
  -d '{"firstName":"Ana","lastName":"Silva","address":"Belo Horizonte","gender":"Female","enabled":true}'

# Buscar pessoa
curl -i "$API_BASE/api/person/v1/10" -H 'Accept: application/json'

# Atualizar pessoa: ID no corpo; enabled não é atualizado por este método
curl -i -X PUT "$API_BASE/api/person/v1" \
  -H 'Content-Type: application/json' \
  -d '{"id":10,"firstName":"Ana","lastName":"Souza","address":"Diamantina","gender":"Female"}'

# Desativar pessoa
curl -i -X PATCH "$API_BASE/api/person/v1/10" -H 'Accept: application/json'

# Excluir pessoa
curl -i -X DELETE "$API_BASE/api/person/v1/10"

# Criar livro
curl -i -X POST "$API_BASE/api/book/v1" \
  -H 'Content-Type: application/json' \
  -d '{"author":"Autora Exemplo","title":"Estudando Spring","price":59.90,"launchDate":"2026-01-15T10:00:00"}'

# Listar e consultar livros
curl -i "$API_BASE/api/book/v1" -H 'Accept: application/json'
curl -i "$API_BASE/api/book/v1/20" -H 'Accept: application/json'

# Atualizar livro
curl -i -X PUT "$API_BASE/api/book/v1" \
  -H 'Content-Type: application/json' \
  -d '{"id":20,"author":"Autora Exemplo","title":"Estudando Spring, edição revisada","price":64.90,"launchDate":"2026-02-15T10:00:00"}'

# Excluir livro
curl -i -X DELETE "$API_BASE/api/book/v1/20"

# Solicitar XML
curl -i "$API_BASE/api/person/v1/1" -H 'Accept: application/xml'

# Exercitar logs
curl -i "$API_BASE/test-log"
```

Não é necessário enviar `Authorization`: não há autenticação implementada. Estes exemplos não enviam `Origin`; chamadas feitas por páginas web de outra origem passam pela configuração CORS descrita abaixo.

## 9. HATEOAS

`PersonDTO` e `BookDTO` estendem `RepresentationModel`. Cada serviço acrescenta links usando `linkTo(methodOn(Controller.class).metodo(...))`, evitando montar manualmente os caminhos.

| Relação | Método informado por `withType` | Destino |
| --- | --- | --- |
| `self` | GET | Consulta do próprio recurso por ID |
| `findAll` | GET | Coleção de pessoas ou livros |
| `create` | POST | Coleção correspondente |
| `update` | PUT | Coleção correspondente |
| `disable` | PATCH | Pessoa por ID; apenas pessoas |
| `delete` | DELETE | Recurso por ID |

Os links são acrescentados a cada item da listagem e às respostas individuais de consulta, criação, atualização e desativação. Não há um envelope paginado ou `CollectionModel` criado pelos controllers.

O código usa `withType("GET")`, por exemplo, para armazenar o verbo como metadado. Isso não executa a ação nem transforma o link em autorização; o atributo `type` de um link não deve ser confundido com o método HTTP real da requisição. A representação exata dos links no JSON/XML depende do conversor e da configuração HATEOAS, por isso os exemplos de entrada não pressupõem um formato de saída `_links` validado.

## 10. Serviços, transações e desativação

As buscas individuais utilizam `findById`, que retorna `Optional`. Pessoas e as operações de atualização/exclusão de livros convertem ausência em `ResourceNotFoundException`. A consulta individual de livro usa `RuntimeException`, gerando a diferença de status documentada.

Criações e atualizações verificam se o DTO inteiro é nulo, mas não validam individualmente campos vazios, formatos, comprimentos ou regras de negócio. `@Column(nullable = false)` é configuração de persistência, não substitui Bean Validation na entrada HTTP. Não há uso de `@Valid`, `@NotBlank` ou `@NotNull` nos DTOs.

A desativação de pessoa executa:

1. Verificação da existência do ID.
2. JPQL `UPDATE Person p SET p.enabled = false WHERE p.id = :id`.
3. Limpeza automática do contexto de persistência pelo `@Modifying(clearAutomatically = true)`.
4. Nova leitura da pessoa, conversão para DTO e inclusão de links.

O método de serviço usa `jakarta.transaction.Transactional`, agrupando suas operações em uma transação. A limpeza do contexto evita reutilizar a entidade carregada antes do update em massa com um valor antigo de `enabled`.

Transações estão relacionadas às propriedades ACID: atomicidade, consistência, isolamento e durabilidade. A anotação delimita a transação; restrições, isolamento e garantias concretas também dependem do banco. Não há configuração explícita de isolamento, bloqueio ou propagação personalizada.

Os demais serviços não declaram uma transação própria abrangendo todo o método; utilizam as operações de repositório e suas configurações transacionais. Desativar mantém o registro, enquanto DELETE o remove fisicamente. As consultas comuns continuam retornando pessoas desativadas.

## 11. Erros e respostas de exceção

`CustomEntityResponseHandler` combina `@ControllerAdvice`, `@RestController` e herança de `ResponseEntityExceptionHandler`.

| Exceção | Status definido no handler | Situação |
| --- | --- | --- |
| `ResourceNotFoundException` | 404 | Registro não encontrado nos fluxos que usam essa exceção |
| `RequiredObjectIsNullException` | 400 | DTO inteiro nulo em criação/atualização |
| `Exception` | 500 | Tratamento genérico para demais exceções que chegam a esse handler |

Corpo definido pelo record `ExceptionResponse`:

```text
{
  "timestemp": <data/hora serializada>,
  "message": <mensagem da exceção>,
  "details": <descrição da requisição, por exemplo uri=/api/person/v1/999>
}
```

O nome real do campo é `timestemp`, com essa grafia. Seu tipo Java é `Date`; não foi estabelecido aqui um formato de serialização confirmado em runtime.

A mensagem padrão de objeto nulo é `It is not possible nullable values.`. A mensagem de recurso ausente é `No records found for this ID!`. Na consulta de livro há a mensagem divergente `No records found for) this ID!`.

`RequiredObjectIsNullException` tem `@ResponseStatus(NOT_FOUND)`, embora o handler dedicado retorne `BAD_REQUEST`. No fluxo atendido por esse handler, a resposta explícita é 400.

Falhas tratadas pela classe base do Spring MVC, como certos erros de conversão ou corpo inválido, não necessariamente usam `ExceptionResponse`. Rejeições CORS também podem acontecer antes do controller e usar outro corpo. Não existe um envelope único demonstrado para todos os erros HTTP.

## 12. Banco e migrations Flyway

Diretório: [src/main/resources/db/migration](src/main/resources/db/migration).

O padrão de nomes é `V<versão>__<descrição>.sql`, com dois sublinhados. A integração Flyway presente no classpath permite aplicar migrations pendentes na inicialização, usando o datasource da aplicação quando não há configuração separada de runtime. O histórico normalmente é mantido na tabela `flyway_schema_history`.

| Versão | Arquivo | Efeito |
| --- | --- | --- |
| V1 | `V1__Create_Table_Person.sql` | Executa `DROP TABLE IF EXISTS person` e cria a tabela de pessoas |
| V2 | `V2__Populate_Table_Person.sql` | Insere seis pessoas, com IDs explícitos 1, 2, 3, 6, 7 e 8 |
| V3 | `V3__Create_Table_Books.sql` | Cria `books`, com InnoDB e charset `latin1` |
| V4 | `V4__Insert_Data_In_Books.sql` | Insere quinze livros de exemplo |
| V5 | `V5__Alter_Table_Person.sql` | Acrescenta `enabled BIT(1) NOT NULL DEFAULT b'1'` |

V1 contém uma instrução destrutiva se executada sobre uma tabela existente; não deve ser reaplicada manualmente em um banco com dados importantes. A tabela de livros declara `latin1`; a migration de pessoas ajusta temporariamente o charset do cliente, mas não fixa explicitamente o charset da tabela. Não se deve presumir uma política uniforme de charset apenas por esses arquivos.

`ddl-auto: none` indica que a evolução do esquema está entregue aos scripts. O banco `rest_with_spring_boot` precisa estar disponível para a conexão; não há `CREATE DATABASE` nos scripts examinados.

O `flyway-maven-plugin` também possui URL, usuário e senha próprios no `pom.xml`. Executar o plugin pela linha de comando usa essa configuração Maven, que é separada de `application.yml` e das variáveis `SPRING_DATASOURCE_*`. Não assumir que sobrescrever o datasource da aplicação altera automaticamente o destino de um comando Maven do Flyway.

Os arquivos `PersonControllerJsonTest.java` e `PersonControllerXmlTest.java` estão dentro de `src/main/resources/db/migration`, com pacotes/imports `br.com.erudio`. São arquivos de testes de referência deslocados: não são migrations Java Flyway e não pertencem ao source set de testes Maven. No build padrão são tratados como recursos, podendo acompanhar o JAR, sem executar seus testes.

## 13. Configurações da aplicação

Fontes: [application.yml principal](src/main/resources/application.yml) e [application.yml de testes](src/test/resources/application.yml).

### 13.1 Configuração principal

| Propriedade | Valor/efeito observado |
| --- | --- |
| `spring.application.name` | `rest-with-spring-boot` |
| `spring.datasource.driver-class-name` | `com.mysql.cj.jdbc.Driver` |
| `spring.datasource.url` | MySQL em `localhost:3306`, banco `rest_with_spring_boot`, parâmetros `useTimezone=true&serverTimezone=UTC` |
| `spring.datasource.username` | `root` |
| `spring.datasource.password` | Senha local literal presente no arquivo; não repetida neste documento |
| `spring.jpa.hibernate.ddl-auto` | `none` |
| `spring.jpa.properties.hibernate.dialect` | `org.hibernate.dialect.MySQL8Dialect` |
| `spring.jpa.show_sql` | `false`: desativa a opção de exibição SQL do Hibernate |
| `spring.jpa.open-in-view` | `false`: desabilita manter o contexto de persistência aberto durante toda a requisição web |
| `logging.level.br.com.TiagoSecundo` | `WARN` |
| `cors.originPatterns` | String com `http://localhost:8080, http://localhost:8088` |

Não há porta HTTP explícita no arquivo principal, perfis Spring declarados ou configuração própria de pool de conexões. `logging.level.root` está comentado.

### 13.2 Sobrescrita por ambiente

O padrão de configuração externalizada permite fornecer propriedades sem editar o YAML. Exemplos de variáveis pertinentes:

| Variável | Propriedade |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `spring.datasource.url` |
| `SPRING_DATASOURCE_USERNAME` | `spring.datasource.username` |
| `SPRING_DATASOURCE_PASSWORD` | `spring.datasource.password` |
| `SERVER_PORT` | `server.port` |

O uso dessas variáveis nos exemplos é uma forma de execução, não a descrição de um arquivo `.env` ou mecanismo de secrets já implementado.

### 13.3 Configuração de testes

O YAML de testes define porta 8888, driver MySQL, as mesmas opções JPA e nível WARN. Não contém URL, usuário ou senha de datasource; a intenção é recebê-los do inicializador Testcontainers.

As origens estão sob `server.cors.originPatterns`, diferentemente de `cors.originPatterns` esperado pela configuração Java. Não há `@ActiveProfiles` ou perfil `test` explícito: trata-se de um recurso `application.yml` no classpath de testes.

### 13.4 CORS

CORS controla o acesso de páginas de uma origem a outra pelo navegador. Não autentica usuários e não restringe, por si só, clientes como cURL.

A intenção de `WebConfig.addCorsMappings` é aplicar a todas as rotas (`/**`), permitir métodos com `allowedMethods("*")` e permitir credenciais com `allowCredentials(true)`.

Há três inconsistências concretas:

1. `@Value("${cors.originPatterns:default")` não fecha o placeholder com `}`.
2. `corsOriginPatterns.split("")` separa caracteres, em vez de separar as duas origens por vírgula e tratar espaços.
3. O YAML de testes posiciona a propriedade sob `server.cors`, em outro caminho.

Além disso, o nome da propriedade fala em padrões, mas a API chamada é `allowedOrigins`, não `allowedOriginPatterns`. As origens atualmente listadas são URLs exatas. Por essas razões, não é correto afirmar que as duas origens estão efetivamente liberadas no estado atual.

## 14. Swagger e OpenAPI

`PersonControllerDoc` e `BookControllerDoc` descrevem operações com `@Operation`, respostas com `@ApiResponse`, schemas com `@Schema`/`@ArraySchema` e tipos de conteúdo com `@Content`. Os controllers implementam essas interfaces e possuem tags próprias.

Pontos de atenção:

- `OpenApiConfig.customOpenAPI()` cria um objeto com título, versão, descrição, termos de serviço e referência à licença Apache 2.0, mas não tem `@Bean`; não há registro explícito desse objeto para personalizar o Springdoc.
- O título escrito no método cita Java 17, enquanto o build e o Docker usam Java 21.
- Os dois YAMLs usam `sping-doc`, não `springdoc`. Assim, o bloco não configura o Springdoc conforme a intenção descrita por suas chaves.
- A opção `use-root-path` está ainda dentro de `swagger-ui.paths`, em uma estrutura divergente da opção usual `springdoc.swagger-ui.use-root-path`. Não presumir que a raiz `/` encaminhe ao Swagger.
- As interfaces anunciam 401, mas não existe Spring Security/autenticação implementada. Anotações de documentação não criam essas regras.
- Algumas respostas documentadas, como 204 em buscas/listagens ou 200 com DTO no DELETE, não correspondem ao retorno normal do controller.
- As tags variam entre `people`, `books`, `book`, `create` e `update`.

A presença de uma referência a Apache 2.0 nos metadados pretendidos da API não substitui um arquivo de licença do repositório.

## 15. Logs

Os serviços e `TestLogController` usam SLF4J com `LoggerFactory`. Existem mensagens de consulta, criação, atualização, desativação e exclusão.

Com o nível WARN para `br.com.TiagoSecundo`, mensagens INFO e DEBUG desse pacote ficam filtradas; WARN e ERROR permanecem elegíveis para saída. Isso explica por que várias mensagens dos serviços podem não aparecer.

`BookService` cria seu logger com o nome de `PersonService`, fazendo com que mensagens de livros apareçam sob a categoria de pessoas. Não há configuração própria de arquivo de log, correlação por requisição, tracing ou métricas. Não foi encontrada dependência de Actuator nem rota de health check implementada.

## 16. Execução local e build

Pré-requisitos: JDK 21, Maven instalado e MySQL disponível. Para os testes de integração, Docker também precisa estar acessível. A imagem MySQL usada nesses testes é `mysql:9.1.0`; a configuração local aponta apenas para um servidor MySQL, sem fixar sua versão.

Em um ambiente de estudos vazio, criar o banco pelo cliente MySQL, se necessário:

```sql
CREATE DATABASE IF NOT EXISTS rest_with_spring_boot;
```

Configurar credenciais e executar:

```bash
export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/rest_with_spring_boot?useTimezone=true&serverTimezone=UTC'
export SPRING_DATASOURCE_USERNAME='usuario_do_banco'
export SPRING_DATASOURCE_PASSWORD='substitua_pela_senha_local'
mvn spring-boot:run
```

Alternativa por JAR:

```bash
mvn clean package -DskipTests
java -jar target/rest-with-spring-boot-0.0.1-SNAPSHOT.jar
```

`-DskipTests` pula a execução dos testes, mas não necessariamente a compilação de suas fontes. Não é evidência de que a suíte passou. `mvn clean package` sem essa opção inclui a execução dos testes descobertos pelo Maven.

Os problemas de entidade/configuração registrados neste documento podem bloquear o startup mesmo após um build bem-sucedido. Não foram executados esses comandos durante a documentação.

## 17. Docker

O [Dockerfile](Dockerfile) contém:

```dockerfile
FROM eclipse-temurin:21
ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
```

A imagem recebe um JAR previamente compilado. Não há etapa Maven dentro do Docker, build multi-stage, `EXPOSE`, `HEALTHCHECK`, usuário próprio ou serviço MySQL embutido. A ausência de `EXPOSE` não impede publicar uma porta com `-p`.

Exemplo de preparação da imagem, fornecendo o nome exato do artefato:

```bash
mvn clean package -DskipTests
docker build \
  --build-arg JAR_FILE=target/rest-with-spring-boot-0.0.1-SNAPSHOT.jar \
  -t rest-with-spring-boot:local .
```

O argumento explícito evita ambiguidades caso `target/` contenha vários arquivos `.jar`. O `docker build` precisa ser executado com a raiz do projeto como contexto.

Exemplo de execução com um MySQL já acessível pela rede do container:

```bash
export SPRING_DATASOURCE_URL='jdbc:mysql://host-do-mysql:3306/rest_with_spring_boot?useTimezone=true&serverTimezone=UTC'
export SPRING_DATASOURCE_USERNAME='usuario_do_banco'
export SPRING_DATASOURCE_PASSWORD='substitua_pela_senha_local'

docker run --rm --name biblioteca-api \
  -p 8080:8080 \
  -e SPRING_DATASOURCE_URL \
  -e SPRING_DATASOURCE_USERNAME \
  -e SPRING_DATASOURCE_PASSWORD \
  rest-with-spring-boot:local
```

Substituir `host-do-mysql` por um endereço resolvível e acessível no container. Se o MySQL estiver em outro container, ambos precisam compartilhar uma rede apropriada e a URL pode usar o nome desse serviço/container. `localhost` dentro do container da API aponta para o próprio container, não para o computador hospedeiro.

Persistência dos dados pertence ao servidor MySQL e aos volumes configurados para ele. Este repositório não contém Compose nem configuração de volume do banco. Os containers usados por Testcontainers são infraestrutura de teste separada desse Dockerfile.

## 18. Testes

### 18.1 Organização e cobertura observada

| Arquivo/conjunto | Tipo | Conteúdo atual |
| --- | --- | --- |
| `unittest/mapper/ObjectMapperTest.java` | Unitário | Quatro testes de conversão de pessoa: entidade/DTO e listas nos dois sentidos |
| `services/PersonServiceTest.java` | Unitário com Mockito | Busca, criação, atualização, entradas nulas, exclusão e método de listagem vazio |
| `services/BookServiceTest.java` | Código comentado | Arquivo inteiro comentado; não fornece testes executáveis |
| `unittest/mapper/mocks/MockPerson.java` | Fábrica de dados | Pessoas e listas com 14 objetos; não inicializa `enabled` |
| `unittest/mapper/mocks/MockBook.java` | Fábrica de dados | Livros e listas com 14 objetos; usa `LocalDateTime.now()` |
| `integrationtests/controllers/withjson/PersonControllerTest.java` | Integração HTTP | Intenção de testar criação, CORS, busca, desativação, exclusão e listagem |
| `integrationtests/swagger/SwaggerIntegrationTest.java` | Integração HTTP | Espera 200 em `/swagger-ui/index.html` e texto `Swagger UI` |
| `integrationtests/testcontainer/AbstractIntegrationTest.java` | Infraestrutura | Inicialização de MySQL e tentativa de injetar propriedades do datasource |
| `integrationtests/dto/PersonDTO.java` | DTO de testes | Representação sem herança HATEOAS |
| Java em `src/main/resources/db/migration` | Referência deslocada | Cenários JSON/XML fora das fontes de teste |

Não foram encontrados testes HTTP ativos de livros ou testes ativos de YAML. A presença de métodos anotados não implica cobertura completa nem suíte aprovada.

### 18.2 Conceitos de teste utilizados

- JUnit 5: `@Test`, `@BeforeEach`, `@TestInstance`, `@TestMethodOrder` e `@Order`.
- Mockito: `@Mock` simula o repositório; `@InjectMocks` fornece dependências ao serviço; `when(...).thenReturn(...)` programa retornos.
- `@SpringBootTest(webEnvironment = DEFINED_PORT)`: inicia a aplicação para testes HTTP em porta definida.
- Rest Assured: encadeamento `given`/`when`/`then`, serialização de corpos e verificação de status.
- Jackson nos testes HTTP: desserialização que ignora campos desconhecidos, permitindo ler DTOs sem modelar todos os metadados de links.
- Testcontainers: `MySQLContainer("mysql:9.1.0")`, inicializador de contexto, `Startables.deepStart` e `MapPropertySource` adicionado com prioridade.

### 18.3 Limitações identificadas

1. O inicializador registra `spring:datasource.url`, `spring:datasource.username` e `spring:datasource.password`, com dois-pontos após `spring`, em vez dos nomes `spring.datasource.*` esperados. A configuração de conexão pretendida pode não ser aplicada.
2. `PersonControllerTest` reinicializa `person` em cada `@BeforeEach`, embora os testes ordenados tentem compartilhar o ID criado anteriormente.
3. O teste de criação envia `person` sem chamar `mockPerson()`. Mesmo o helper não preenche `enabled`.
4. Os testes de origem válida e inválida enviam a mesma origem `http://localhost:8080`, esperando status diferentes.
5. As asserções alternam dados de Juscelino, Richard Stallman e Linus Torvalds; a listagem espera Ayrton Senna e Muhammad Ali, que não correspondem aos registros da migration V2 local.
6. A listagem verifica posições fixas sem ordenação explicitamente definida no repositório.
7. Há filtros de log de requisição duplicados em alguns testes.
8. `TestConfig.ORIGIN_SEMERU` começa com `hhttp://`; `ORIGIN_ERUDIO` usa porta 8084, diferente das duas origens do YAML principal. A constante `Authorization` não representa autenticação implementada.
9. `PersonServiceTest` usa `assertNotNull` sobre o booleano de `anyMatch`, o que não verifica se um link realmente existe. Alguns checks de DELETE procuram relação `update`, em vez de `delete`.
10. O teste `findAll` de pessoas está vazio e o de exclusão não verifica explicitamente a interação de delete. Não há teste unitário específico da desativação nessa classe.
11. O teste de serviço usa simultaneamente `MockitoExtension` e `MockitoAnnotations.openMocks(this)`, duas formas de inicializar mocks.
12. A porta fixa 8888 pode conflitar com outro processo ou outra execução concorrente.

### 18.4 Comandos de referência

```bash
# Selecionar os testes unitários ativos de mapper e serviço
mvn -Dtest=ObjectMapperTest,PersonServiceTest test

# Selecionar os testes HTTP; requer Docker e inicialização da aplicação
mvn -Dtest=PersonControllerTest,SwaggerIntegrationTest test

# Executar todos os testes descobertos
mvn test
```

Não há configuração de Maven Failsafe ou separação por perfil entre testes unitários e de integração. Os nomes das classes de integração terminam em `Test` e podem ser descobertos na fase `test` junto com os unitários. Mesmo uma seleção com `-Dtest` não elimina a compilação das demais fontes de teste.

Os comandos são referências para trabalho posterior; nenhum resultado de aprovação é afirmado nesta documentação.

## 19. Pontos de atenção consolidados

Esta seção registra o estado encontrado, sem aplicar correções.

| Área | Situação | Consequência ou cuidado ao estudar |
| --- | --- | --- |
| Inicialização JPA | `@Temporal` aplicado ao preço `Double` | Pode impedir a criação do contexto de persistência |
| CORS | Placeholder incompleto, divisão por caracteres e chave diferente nos testes | Origens declaradas não equivalem a origens corretamente habilitadas |
| Testcontainers | Chaves `spring:datasource.*` | Datasource de teste pode não receber a conexão do container |
| YAML | Conversor não registrado explicitamente | Formato anunciado nos endpoints tem implementação incompleta |
| OpenAPI | Falta de `@Bean`, `sping-doc` e hierarquia inadequada de opção | Personalizações pretendidas podem não ser aplicadas |
| Consulta de livro ausente | Lança `RuntimeException` | Status 500 em vez de tratamento de recurso ausente |
| Pessoa ativa | Campo Java sem padrão; PUT ignora `enabled` | Informar ativação na criação; atualização não reativa |
| Validação | Apenas DTO inteiro nulo é verificado | Campos inválidos podem chegar à persistência |
| Modelo versus SQL | Diferenças de ID, tipos, nulabilidade e tamanhos em livros | Entidade não descreve exatamente o esquema criado |
| Credenciais | Valores locais literais no YAML e no plugin Flyway | Configurações de aplicação e plugin são independentes; evitar propagá-los |
| Migrations | V1 contém DROP; seeds fixos | Usar banco de estudos e considerar o histórico já aplicado |
| Testes | Cenários inconsistentes, assertions fracas e livro comentado | Não presumir comportamento validado apenas pela existência dos arquivos |
| Logs | Logger de livro usa categoria de pessoa | Origem das mensagens fica confusa |
| Contrato de erro | Campo `timestemp` e status conflitante na exceção nula | Documentar o retorno real, sem normalizar silenciosamente |
| Arquivos deslocados | Java de teste em resources | Não conta como teste executado e pode ser empacotado como recurso |

Não há implementação de Spring Security, JWT, autorização por papéis, cache, mensageria, tarefas agendadas, upload, auditoria, paginação ou domínio de empréstimos. Esses itens são possibilidades futuras, não capacidades atuais.

## 20. Roteiro de estudo sugerido

1. Ler `Startup` e o `pom.xml` para entender inicialização e dependências.
2. Acompanhar um GET desde o controller até o repository, observando `Optional` e tratamento de ausência.
3. Comparar entidade, DTO e mapper para compreender persistência versus transporte.
4. Seguir POST e PUT, observando ID, `save`, campos copiados e ausência de validação por campo.
5. Estudar as migrations ao lado das entidades, identificando as diferenças de esquema.
6. Seguir a desativação de pessoa para compreender transação, JPQL e contexto de persistência.
7. Explorar links HATEOAS e negociação por `Accept`/`Content-Type`.
8. Comparar as anotações OpenAPI com as respostas efetivamente definidas pelos controllers.
9. Estudar testes unitários isolados e, depois, integração com aplicação HTTP e MySQL real em container.
10. Relacionar o JAR gerado pelo Maven ao Dockerfile e às variáveis de configuração externas.

Para investigar uma funcionalidade, começar pelo arquivo correspondente em `controllers`, seguir para `services` e `repository` e conferir `model`, DTO e migration. Essa sequência ajuda a distinguir o comportamento pretendido pelo curso do comportamento que a versão local implementa.

## 21. Atualização das migrations — 14/10/2026

Esta seção complementa o levantamento original, sem representar uma nova revisão de todo o código.

- `V6__Populate__Many__Table__Person.sql`: acrescenta 1.000 pessoas. Em 13/10/2026, a tentativa anterior que falhou foi reparada com Flyway, a versão corrigida foi aplicada e as seis migrations foram validadas no banco local. Naquela verificação, a tabela `person` continha 1.007 registros.
- [V7__Populate__Book.sql](src/main/resources/db/migration/V7__Populate__Book.sql): acrescenta 30 livros fictícios para estudos. Usa um único INSERT na tabela `books`, com as colunas `author`, `launch_date`, `price` e `title`. O ID é gerado pelo banco. Os autores, títulos, datas e preços são dados de exemplo, sem pretensão de descrever publicações reais.

A V7 foi criada após conferir `Book.java` e o esquema da V3. Utiliza datas fixas no formato `YYYY-MM-DD HH:MM:SS.ffffff`, preços positivos com duas casas decimais e textos dentro dos limites declarados na entidade. A migration não foi executada como parte dessa criação; será aplicada pelo Flyway na próxima inicialização, se estiver pendente e a configuração do banco estiver disponível.

## 22. Revisão de REST e HATEOAS — 19/10/2026

O [README.md](README.md) contém uma nova análise estática de controllers, services, DTOs e componentes relacionados, com foco no contrato HTTP e nos quatro níveis de Richardson. Esta atualização preserva o levantamento anterior e registra mudanças já presentes no código local:

- As coleções de pessoas e livros passaram a retornar `PagedModel<EntityModel<DTO>>`, com `page`, `size` e `direction`. A ordenação é por `firstName` para pessoas e `title` para livros. O padrão literal de `direction` é `"12"`, que seleciona ASC pelo desvio atual do controller.
- Existe `GET /api/person/v1/findPeopleByName/{firstName}`, com busca paginada por trecho de nome. O service fornece ao assembler links baseados na listagem geral, perdendo a referência ao filtro.
- Os links de página usam a representação textual de `Sort` no argumento `direction`, embora o controller espere `desc` ou selecione ASC. Os links `findAll` dos itens fixam `page=1`, `size=12` e `direction=asc`.
- `BookService.findAll` tenta converter a página inteira em `BookDTO` dentro do mapeamento de cada item, sem chamar o helper de links. A listagem de livros deve ser tratada como parcial.
- Os DTOs possuem `@Relation`: `people` para pessoas e `book` para livros. O JSON exato não foi comprovado por execução.
- O atributo `type` de um link descreve tipo de mídia; o uso de `withType("GET")` e outros verbos não define controles padronizados de ações HTTP.
- A avaliação identifica uma base de nível 2 e mecanismos de nível 3 parcialmente implementados. Não afirma conformidade REST completa nem navegação por hipermídia validada.
- O teste HTTP de listagem ainda espera uma lista simples, enquanto o retorno atual é paginado. A presença dos testes não comprova o contrato novo.

Nenhuma classe Java, configuração, dependência, migration ou teste foi alterado nesta revisão. Aplicação, testes, containers e migrations não foram executados. As mudanças desta tarefa se limitam à documentação Markdown.

package br.com.TiagoSecundo.rest_with_spring_boot.integrationtests.controllers;


import br.com.TiagoSecundo.rest_with_spring_boot.config.TestConfig;
import br.com.TiagoSecundo.rest_with_spring_boot.integrationtests.dto.PersonDTO;
import br.com.TiagoSecundo.rest_with_spring_boot.integrationtests.dto.wrappers.json.WrapperPersonDTO;
import br.com.TiagoSecundo.rest_with_spring_boot.integrationtests.testcontainer.AbstractIntegrationTest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.HeaderConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.log.LogDetail;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/*
*  Essa classe serve para testar a API de Person, utilizando o RestAssured para fazer requisições HTTP e verificar as respostas.
*  Ela é anotada com @SpringBootTest para carregar o contexto do Spring Boot e definir o ambiente de teste.
*  A anotação @TestMethodOrder(MethodOrderer.OrderAnnotation.class) é usada para garantir que os testes sejam executados em uma ordem específica,
* definida pelas anotações @Order em cada metodo de teste. Os cenários de consulta, desativação e exclusão criam seus próprios registros.
*  A classe possui métodos de teste para criar, buscar, atualizar, deletar e listar pessoas, além de u
* m metodo auxiliar para configurar uma pessoa de teste.
* */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PersonControllerTest extends AbstractIntegrationTest {

    private RequestSpecification specification;
    private ObjectMapper objectMapper;

    private PersonDTO person;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

        person = new PersonDTO();
        mockPerson();

        specification = new RequestSpecBuilder()
                .setConfig(RestAssuredConfig.config().headerConfig(HeaderConfig.headerConfig()
                        .overwriteHeadersWithName(TestConfig.HEADER_PARAM_ORIGIN)))
                .addHeader(TestConfig.HEADER_PARAM_ORIGIN, TestConfig.ORIGIN_LOCAL)
                .setBasePath("/api/person/v1")
                .setPort(TestConfig.SERVER_PORT)
                .setContentType(MediaType.APPLICATION_JSON_VALUE)
                .setAccept(MediaType.APPLICATION_JSON_VALUE)
                .addFilter(new RequestLoggingFilter(LogDetail.ALL))
                .addFilter(new ResponseLoggingFilter(LogDetail.ALL))
                .build();
    }

    @AfterEach
    void tearDown() {
        if (person.getId() != null) {
            given(specification)
                    .pathParam("id", person.getId())
                    .when()
                    .delete("/{id}")
                    .then()
                    .statusCode(204);
        }
    }

    @Test
    @Order(1)
    void create() throws JsonProcessingException {
        person = createPerson();
        assertPersonData(person, person.getId(), true);
    }

    @Test
    @Order(2)
    void createWithWrongOrigin() {
        var content = given(specification)
                .header(TestConfig.HEADER_PARAM_ORIGIN, "https://origem-nao-permitida.example")
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                    .body(person)
                .when()
                    .post()
                .then()
                    .statusCode(403)
                .extract()
                    .body()
                        .asString();

        assertEquals("Invalid CORS request", content);
    }

    @Test
    @Order(3)
    void findById() throws JsonProcessingException {
        person = createPerson();
        Long expectedId = person.getId();

        var content = given(specification)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .pathParam("id", person.getId())
                .when()
                .get("{id}")
                .then()
                .statusCode(200)
                .extract()
                .body()
                .asString();

        PersonDTO foundPerson = objectMapper.readValue(content, PersonDTO.class);
        assertPersonData(foundPerson, expectedId, true);
    }
    @Test
    @Order(4)
    void disableTest() throws JsonProcessingException {
        person = createPerson();
        Long expectedId = person.getId();

        var content = given(specification)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .pathParam("id", person.getId())
                .when()
                .patch("{id}")
                .then()
                .statusCode(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .extract()
                .body()
                .asString();

        PersonDTO disabledPerson = objectMapper.readValue(content, PersonDTO.class);
        assertPersonData(disabledPerson, expectedId, false);

        var persistedContent = given(specification)
                .pathParam("id", expectedId)
                .when()
                .get("/{id}")
                .then()
                .statusCode(200)
                .extract().asString();

        PersonDTO persistedPerson = objectMapper.readValue(persistedContent, PersonDTO.class);
        assertPersonData(persistedPerson, expectedId, false);
    }

    @Test
    @Order(5)
    void deleteTest() throws JsonProcessingException {
        person = createPerson();
        Long deletedId = person.getId();

        var content = given(specification)
                .pathParam("id", person.getId())
                .when()
                .delete("{id}")
                .then()
                .statusCode(204)
                .extract().asString();

        person.setId(null);
        assertEquals("", content);

        given(specification)
                .pathParam("id", deletedId)
                .when()
                .get("/{id}")
                .then()
                .statusCode(404);
    }


    @Test
    @Order(6)
    void findAllTest() throws JsonProcessingException {

        var content = given(specification)
                .accept(MediaType.APPLICATION_JSON_VALUE)
                .queryParams("page", 3, "size", 12, "direction", "asc")
                .when()
                .get()
                .then()
                .statusCode(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .extract()
                .body()
                .asString();

        WrapperPersonDTO wrapperPersonDTO = objectMapper.readValue(content, WrapperPersonDTO.class);
        List<PersonDTO> people = wrapperPersonDTO.getEmbedded().getPeople();

        PersonDTO personOne = people.get(0);

        assertNotNull(personOne.getId());
        assertTrue(personOne.getId() > 0);

        assertEquals("Alison", personOne.getFirstName());
        assertEquals("Stradling", personOne.getLastName());
        assertEquals("Suite 42", personOne.getAddress());
        assertEquals("Female", personOne.getGender());
        assertFalse(personOne.getEnabled());

        PersonDTO personFour = people.get(4);

        assertNotNull(personFour.getId());
        assertTrue(personFour.getId() > 0);

        assertEquals("Aloysia", personFour.getFirstName());
        assertEquals("Haselwood", personFour.getLastName());
        assertEquals("12th Floor", personFour.getAddress());
        assertEquals("Female", personFour.getGender());
        assertTrue(personFour.getEnabled());
    }

    private PersonDTO createPerson() throws JsonProcessingException {
        var content = given(specification)
                .body(person)
                .when()
                .post()
                .then()
                .statusCode(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .extract().asString();

        PersonDTO createdPerson = objectMapper.readValue(content, PersonDTO.class);
        assertNotNull(createdPerson.getId());
        assertTrue(createdPerson.getId() > 0);
        return createdPerson;
    }

    private void assertPersonData(PersonDTO actual, Long expectedId, boolean enabled) {
        assertEquals(expectedId, actual.getId());
        assertEquals("Juscelino", actual.getFirstName());
        assertEquals("Kubtchek", actual.getLastName());
        assertEquals("Diamantina", actual.getAddress());
        assertEquals("Male", actual.getGender());
        assertEquals(Boolean.valueOf(enabled), actual.getEnabled());
    }

    private void mockPerson() {
        person.setFirstName("Juscelino");
        person.setLastName("Kubtchek");
        person.setAddress("Diamantina");
        person.setGender("Male");
        person.setEnabled(true);
    }

}

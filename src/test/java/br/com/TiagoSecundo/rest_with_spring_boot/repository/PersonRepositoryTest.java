package br.com.TiagoSecundo.rest_with_spring_boot.repository;

import br.com.TiagoSecundo.rest_with_spring_boot.integrationtests.testcontainer.AbstractIntegrationTest;
import br.com.TiagoSecundo.rest_with_spring_boot.model.Person;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(SpringExtension.class)//integra Spring Framework com Junit 5
@DataJpaTest// Configura test pra trabalhar com JPA
@AutoConfigureTestDatabase(replace =  AutoConfigureTestDatabase.Replace.NONE)//desativa criação de banco interno (ex: H2) permitindo trabalhar diretamento com o banco da API
@TestMethodOrder(MethodOrderer.OrderAnnotation.class) //define ordem de execução dos testes
class PersonRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    PersonRepository repository;
    private static Person person;

    @BeforeAll
    static void setUp() {
        person = new Person();
    }

    @Test
    @Order(1)
    void findPeopleByName() {
        Pageable pageable = PageRequest.of(
                0, 12,
                Sort.by(Sort.Direction.ASC, "firstName"));

        person = repository.findPeopleByName("ago", pageable).getContent().get(2);

        assertNotNull(person);
        assertNotNull(person.getId());
        assertEquals("Tiago", person.getFirstName());
        assertEquals("Secundo", person.getLastName());
        assertEquals("Male", person.getGender());
        assertTrue(person.getEnabled());
    }

    @Test
    @Order(2)
    void disablePerson() {

        Long id = person.getId();
        repository.disablePerson(id);

        var result = repository.findById(id);
        person = result.get();
        
        assertNotNull(person);
        assertNotNull(person.getId());
        assertEquals("Tiago", person.getFirstName());
        assertEquals("Secundo", person.getLastName());
        assertEquals("Male", person.getGender());
        assertTrue(person.getEnabled());
    }


}

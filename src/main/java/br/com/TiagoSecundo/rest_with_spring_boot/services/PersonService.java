package br.com.TiagoSecundo.rest_with_spring_boot.services;

import br.com.TiagoSecundo.rest_with_spring_boot.model.Person;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

@Service // estar disponivel onde será feita a injeção de dependência
public class PersonService {

    private final AtomicLong counter = new AtomicLong();

    private Logger logger = Logger.getLogger(PersonService.class.getName());

    public List <Person> findAll(){
        List <Person> persons = new ArrayList<Person>();
        for (int i = 0; i < 8; i++) {
           Person person = mockPerson(i);
           persons.add(person);
        }
        return persons;
    }

    private Person mockPerson(int i) {
        Person person = new Person();
        person.setId(counter.incrementAndGet());
        person.setFirstName("First Name " );
        person.setLastName("Last Name");
        person.setAddress("Made in Brasil");
        person.setGender("Male");
        return person;
    }

    public Person findById(@PathVariable("id") String id){
        logger.info("Finding one person!");

        Person person = new Person();
        person.setId(counter.incrementAndGet());
        person.setFirstName("Tiago");
        person.setLastName("Secundo");
        person.setAddress("São Paulo - SP - Brasil");
        person.setGender("Male");
        return person;
    }
}

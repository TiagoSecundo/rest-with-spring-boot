package br.com.TiagoSecundo.rest_with_spring_boot.services;

import br.com.TiagoSecundo.rest_with_spring_boot.data.dto.PersonDTO;
import br.com.TiagoSecundo.rest_with_spring_boot.exception.ResourceNotFoundException;
import br.com.TiagoSecundo.rest_with_spring_boot.model.Person;
import br.com.TiagoSecundo.rest_with_spring_boot.repository.PersonRepository;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PathVariable;


import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import static br.com.TiagoSecundo.rest_with_spring_boot.mapper.ObjectMapper.parseListObject;
import static br.com.TiagoSecundo.rest_with_spring_boot.mapper.ObjectMapper.parseObject;

@Service // estar disponivel onde será feita a injeção de dependência
public class PersonService {

    private final AtomicLong counter = new AtomicLong();
    private org.slf4j.Logger logger = LoggerFactory.getLogger(PersonService.class.getName());

    @Autowired
    PersonRepository repository;

    public List <PersonDTO> findAll(){
        logger.info("Finding all people!");
        return parseListObject(repository.findAll(), PersonDTO.class);    }

    public PersonDTO findById(Long id) {
        logger.info("Finding one Person!");

        var entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No records found for this ID!"));
        return parseObject(entity, PersonDTO.class);
    }

    public PersonDTO create(PersonDTO person) { //por enquanto vou mockar, depois concerto
        logger.info("Creating one person!");
        var entity = parseObject(person, Person.class);
        return parseObject(repository.save(entity), PersonDTO.class);    }

    public PersonDTO update(PersonDTO person) {
        logger.info("Updating one person!");

        Person entity = repository.findById(person.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No records found for this ID!"));
        entity.setFirstName(person.getFirstName());
        entity.setLastName(person.getLastName());
        entity.setAddress(person.getAddress());
        entity.setGender(person.getGender());

        return parseObject(repository.save(entity), PersonDTO.class);    }

    public ResponseEntity<?> delete(@PathVariable("id") Long id){
        logger.info("Deleting one person");

        Person entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No records found for this Id"));
        repository.delete(entity);
        return ResponseEntity.noContent().build();
    }

}

package br.com.TiagoSecundo.rest_with_spring_boot.services;

import br.com.TiagoSecundo.rest_with_spring_boot.controllers.BookController;
import br.com.TiagoSecundo.rest_with_spring_boot.controllers.PersonController;
import br.com.TiagoSecundo.rest_with_spring_boot.data.dto.BookDTO;
import br.com.TiagoSecundo.rest_with_spring_boot.exception.RequiredObjectIsNullException;
import br.com.TiagoSecundo.rest_with_spring_boot.exception.ResourceNotFoundException;
import br.com.TiagoSecundo.rest_with_spring_boot.model.Book;
import br.com.TiagoSecundo.rest_with_spring_boot.repository.BookRepository;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;
import org.springframework.stereotype.Service;

import java.util.List;

import static br.com.TiagoSecundo.rest_with_spring_boot.mapper.ObjectMapper.parseListObject;
import static br.com.TiagoSecundo.rest_with_spring_boot.mapper.ObjectMapper.parseObject;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Service
public class BookService {
    private org.slf4j.Logger logger = LoggerFactory.getLogger(PersonService.class.getName());

    @Autowired
    BookRepository repository;

    @Autowired
    PagedResourcesAssembler<BookDTO> pagedResourcesAssembler;

    public PagedModel<EntityModel<BookDTO>> findAll (Pageable pageable)
    {
        logger.info("Finding all books");

        var book = repository.findAll(pageable);

        var bookWithLinks = book.map(book1 -> {
            var dto = parseObject(book, BookDTO.class);
            return dto;
        });

        Link findAllLink = WebMvcLinkBuilder.linkTo(
                WebMvcLinkBuilder.methodOn(BookController.class)
                        .findAll(pageable.getPageNumber(), pageable.getPageSize(),
                                String.valueOf(pageable.getSort()))
        ).withSelfRel();

        return pagedResourcesAssembler.toModel(bookWithLinks, findAllLink);
    }

    public BookDTO findById (long id){
        logger.info("Find one Book");
        var entity = repository.findById(id)
                .orElseThrow(() ->
                new RuntimeException("No records found for) this ID!"));
        var dto = parseObject(entity, BookDTO.class);
        addHateoasLinks(dto);
        return dto;
    }

    public BookDTO create(BookDTO book){
        if (book == null) throw new RequiredObjectIsNullException();
        logger.info("Creating one book");
        var entity = parseObject(book, Book.class);
        var bookDTO = parseObject(repository.save(entity), BookDTO.class);
        addHateoasLinks(bookDTO);
        return bookDTO;
    }

    public BookDTO update(BookDTO bookDTO){
        if (bookDTO == null) throw new RequiredObjectIsNullException();
        logger.info("Updating one book!");

        Book entity = repository.findById(bookDTO.getId()).
                orElseThrow(() -> new ResourceNotFoundException("No records found for this ID!"));
        entity.setAuthor(bookDTO.getAuthor());
        entity.setLaunchDate(bookDTO.getLaunchDate());
        entity.setPrice(bookDTO.getPrice());
        entity.setTitle(bookDTO.getTitle());
        var dto = parseObject(repository.save(entity), BookDTO.class);
        addHateoasLinks(dto);
        return dto;
    }

    public void delete(Long id){
        logger.info("Delete one book");

        Book entity = repository
                .findById(id).orElseThrow(() -> new ResourceNotFoundException("No records found for this ID!"));
        repository.delete(entity);
    }



    private void addHateoasLinks(BookDTO dto) {
        dto.add(linkTo(methodOn(BookController.class).findById(dto.getId())).withSelfRel().withType("GET"));
        dto.add(linkTo(methodOn(BookController.class).findAll(1,12,"asc")).withRel("findAll").withType("GET"));
        dto.add(linkTo(methodOn(BookController.class).create(dto)).withRel("create").withType("POST"));
        dto.add(linkTo(methodOn(BookController.class).update(dto)).withRel("update").withType("PUT"));
        dto.add(linkTo(methodOn(BookController.class).delete(dto.getId())).withRel("delete").withType("DELETE"));

    }

}

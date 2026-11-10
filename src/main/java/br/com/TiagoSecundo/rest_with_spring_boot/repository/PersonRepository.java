package br.com.TiagoSecundo.rest_with_spring_boot.repository;

import br.com.TiagoSecundo.rest_with_spring_boot.model.Person;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/*classe repository serve para fazer a comunicação com o banco de dados, ela é responsável por acessar os dados e realizar as operações de
CRUD (Create, Read, Update, Delete) no banco de dados. Ela é uma interface que estende a interface JpaRepository,
que é uma interface do Spring Data JPA que fornece métodos para realizar operações de CRUD e consultas no banco de dados.
A interface JpaRepository é parametrizada com a classe Person e o tipo do ID (Long), o que significa que ela irá trabalhar com a entidade Person e o ID
do tipo Long. Com isso, podemos usar os métodos fornecidos pela interface JpaRepository para realizar operações no banco de dados sem precisar escrever
código SQL diretamente. */
public interface PersonRepository extends JpaRepository<Person, Long> {

    //respeitando os principios que seguem o padrão ACID
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Person p SET p.enabled = false WHERE p.id = :id")
    void disablePerson(@Param("id") Long id);

    //query de consulta, não necessita de Modifyng
    @Query("SELECT p FROM Person p WHERE p.firstName LIKE LOWER(CONCAT ('%', :firstName, '%'))")
    Page<Person> findPeopleByName(@Param("firstName") String firstName, Pageable pageable);
}

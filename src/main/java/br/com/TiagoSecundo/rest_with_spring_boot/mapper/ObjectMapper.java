package br.com.TiagoSecundo.rest_with_spring_boot.mapper;

import com.github.dozermapper.core.DozerBeanMapperBuilder;
import com.github.dozermapper.core.Mapper;

import java.util.ArrayList;
import java.util.List;

public class ObjectMapper {
    // variavel static que serve para armazenar o objeto do tipo Mapper, que é criado usando o DozerBeanMapperBuilder.buildDefault()
    private static Mapper mapper = DozerBeanMapperBuilder.buildDefault();

    // metodo que recebe um objeto de origem e a classe de destino, e retorna o objeto mapeado para a classe de destino
    public static <O, D> D parseObject(O origin, Class<D> destination){
        return mapper.map(origin, destination);
    }
    // metodo que recebe uma lista de objetos de origem e a classe de destino, e retorna uma lista de objetos mapeados para a classe de destino
    public static <O, D> List<D> parseListObject(List<O> origin, Class<D>destination){
        List<D> destinationObjects = new ArrayList<D>();//
        for (Object obj : origin){
            destinationObjects.add(mapper.map(obj, destination));
        }
        return destinationObjects;
    }
}

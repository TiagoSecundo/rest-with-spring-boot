package br.com.TiagoSecundo.rest_with_spring_boot.controllers;

import br.com.TiagoSecundo.rest_with_spring_boot.exception.UnsupportedMathOperationException;
import br.com.TiagoSecundo.rest_with_spring_boot.services.SimpleMath;
import br.com.TiagoSecundo.rest_with_spring_boot.util.ConvertNumber;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/math")//todos os endpoints desse controller terão o prefixo /math
public class MathController {

    @Autowired
    private SimpleMath service;

    @RequestMapping("/sum/{numberOne}/{numberTwo}") // ao passar na função o programa entende que será recebido os parâmetros por query string, ou seja, /math/sum?numberOne=1&numberTwo=2
    public Double sum(@PathVariable String numberOne, @PathVariable String numberTwo) {
        // Se converter falhar, o Handler já resolve tudo. Sem IFs aqui!
        Double num1 = ConvertNumber.convertToDouble(numberOne);
        Double num2 = ConvertNumber.convertToDouble(numberTwo);

        return service.sum(num1, num2);
    }

    @RequestMapping("/sub/{numberOne}/{numberTwo}")
    public Double sub(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo) {
        Double num1 = ConvertNumber.convertToDouble(numberOne);
        Double num2 = ConvertNumber.convertToDouble(numberTwo);

        return service.sub(num1, num2);
    }

    @RequestMapping("/avg/{numberOne}/{numberTwo}")
    public Double avg(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo)
            throws Exception{
        Double num1 = ConvertNumber.convertToDouble(numberOne);
        Double num2 = ConvertNumber.convertToDouble(numberTwo);

        return service.avg(num1, num2);
    }

    @RequestMapping("/div/{numberOne}/{numberTwo}")
    public Double div(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo)
            throws Exception{
        Double num1 = ConvertNumber.convertToDouble(numberOne);
        Double num2 = ConvertNumber.convertToDouble(numberTwo);

        return service.div(num1, num2);
    }

    @RequestMapping("/mult/{numberOne}/{numberTwo}")
    public Double mult(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo)
            throws Exception{
        Double num1 = ConvertNumber.convertToDouble(numberOne);
        Double num2 = ConvertNumber.convertToDouble(numberTwo);

        return num1 * num2;
    }

    @RequestMapping("/sqrt/{numberOne}")
    public Double sqrt(@PathVariable("numberOne") String numberOne)
            throws Exception{
        Double num1 = ConvertNumber.convertToDouble(numberOne);

        return service.sqrt(num1);
    }


}

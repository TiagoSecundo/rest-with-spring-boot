package br.com.TiagoSecundo.rest_with_spring_boot.controllers;

import br.com.TiagoSecundo.rest_with_spring_boot.exception.UnsupportedMathOperationException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/math")//todos os endpoints desse controller terão o prefixo /math
public class MathController {

    @RequestMapping("/sum/{numberOne}/{numberTwo}") // ao passar na função o programa entende que será recebido os parâmetros por query string, ou seja, /math/sum?numberOne=1&numberTwo=2
    public Double sum(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo) // essa tag é responsavel por mapear os parâmetros recebidos na URL para as variáveis do método
            throws Exception{
        if (!isNumeric(numberOne) || !isNumeric(numberTwo)) throw new UnsupportedMathOperationException("Please set a numeric value!");
        return convertToDouble(numberOne) + convertToDouble(numberTwo);
    }

    @RequestMapping("/sub/{numberOne}/{numberTwo}") // ao passar na função o programa entende que será recebido os parâmetros por query string, ou seja, /math/sum?numberOne=1&numberTwo=2
    public Double sub(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo) // essa tag é responsavel por mapear os parâmetros recebidos na URL para as variáveis do método
            throws Exception{
        if (!isNumeric(numberOne) || !isNumeric(numberTwo)) throw new UnsupportedMathOperationException("Please set a numeric value!");
        return convertToDouble(numberOne) - convertToDouble(numberTwo);
    }

    @RequestMapping("/avg/{numberOne}/{numberTwo}") // ao passar na função o programa entende que será recebido os parâmetros por query string, ou seja, /math/sum?numberOne=1&numberTwo=2
    public Double avg(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo) // essa tag é responsavel por mapear os parâmetros recebidos na URL para as variáveis do método
            throws Exception{
        if (!isNumeric(numberOne) || !isNumeric(numberTwo)) throw new UnsupportedMathOperationException("Please set a numeric value!");
        return convertToDouble(numberOne) + convertToDouble(numberTwo) /2;
    }

    @RequestMapping("/div/{numberOne}/{numberTwo}")
    public Double div(@PathVariable("numberOne") String numberOne,
                      @PathVariable("numberTwo") String numberTwo) // essa tag é responsavel por mapear os parâmetros recebidos na URL para as variáveis do método
            throws Exception{
        if (!isNumeric(numberOne) || !isNumeric(numberTwo)) throw new UnsupportedMathOperationException("Please set a numeric value!");
        return convertToDouble(numberOne) / convertToDouble(numberTwo);
    }

    @RequestMapping("/sqrt/{numberOne}")
    public Double sqrt(@PathVariable("numberOne") String numberOne) // essa tag é responsavel por mapear os parâmetros recebidos na URL para as variáveis do método
            throws Exception{
        if (!isNumeric(numberOne)) throw new UnsupportedMathOperationException("Please set a numeric value!");
        return Math.sqrt(convertToDouble(numberOne));
    }

    private Double convertToDouble(String strNumber) throws IllegalAccessException {
        if (strNumber == null || strNumber.isEmpty()) throw new UnsupportedMathOperationException("Please set a numeric value!"); // lança uma exceção personalizada caso a string seja nula ou vazia
        String number = strNumber.replace(",", ".");
        return Double.parseDouble(number); // converte a string para um número do tipo Double, considerando o ponto como separador decimal
    }

    private boolean isNumeric(String strNumber) {
        if (strNumber == null || strNumber.isEmpty()) return false;
        String number = strNumber.replace(",", ".");
        return (number.matches("[+-]?[0-9]*\\.?[0-9]+")); // expressão regular para validar se a string é um número, considerando números inteiros e decimais, com ou sem sinal de mais ou menos

    }
}

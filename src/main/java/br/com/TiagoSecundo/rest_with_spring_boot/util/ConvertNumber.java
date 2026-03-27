package br.com.TiagoSecundo.rest_with_spring_boot.util;

import br.com.TiagoSecundo.rest_with_spring_boot.exception.UnsupportedMathOperationException;

public class ConvertNumber {

    public static Double convertToDouble(String strNumber) {
        if (strNumber == null || strNumber.isEmpty()) throw new UnsupportedMathOperationException("Please set a numeric value!");
        String number = strNumber.replace(",", ".");
        return Double.parseDouble(number); // converte a string para um número do tipo Double, considerando o ponto como separador decimal
    }

    public static boolean isNumeric(String strNumber) {
        if (strNumber == null || strNumber.isEmpty()) return false;
        String number = strNumber.replace(",", ".");
        return (number.matches("[+-]?[0-9]*\\.?[0-9]+")); // expressão regular para validar se a string é um número, considerando números inteiros e decimais, com ou sem sinal de mais ou menos

    }
}

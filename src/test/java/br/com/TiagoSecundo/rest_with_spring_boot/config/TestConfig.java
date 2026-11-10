package br.com.TiagoSecundo.rest_with_spring_boot.config;

public interface TestConfig {
    int SERVER_PORT = 8888;
    String HEADER_PARAM_AUTHORIZATION = "Authorization";
    String HEADER_PARAM_ORIGIN = "Origin";

    String ORIGIN_ERUDIO = "http://localhost:8084";
    String ORIGIN_SEMERU = "hhttp://localhost:8088";
    String ORIGIN_LOCAL = "http://localhost:8080";

}

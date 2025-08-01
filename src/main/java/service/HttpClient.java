package service;

public class HttpClient {
    public String get(String url) {
        // Simulate HTTP call logging
        System.out.println("Making HTTP GET request to: " + url);
        
        if (url.contains("cpf=94548325069")) {
            return "{\"cpf\": \"94548325069\", \"rating\": \"good\"}";
        }
        return "{\"cpf\": \"unknown\", \"rating\": \"unknown\"}";
    }
}
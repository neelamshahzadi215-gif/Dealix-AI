
package com.dealix.dealix_backend;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceOyeHttpClientTest {

    @Test
    void testProductPageUsingJavaHttpClient() throws Exception {

        String url =
                "https://priceoye.pk/mobiles/samsung/samsung-galaxy-s25-ultra";

        System.out.println("\n========== PRICEOYE HTTP CLIENT TEST ==========");

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "DealixAI/1.0")
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        System.out.println("HTTP STATUS: " + response.statusCode());
        System.out.println("HTML SIZE: " + response.body().length());

        assertEquals(200, response.statusCode());

        // Save actual HTML as a permanent test fixture
        Path fixtureDirectory = Path.of("src", "test", "resources");

        Files.createDirectories(fixtureDirectory);

        Path fixtureFile = fixtureDirectory.resolve(
                "priceoye-product.html"
        );

        Files.writeString(fixtureFile, response.body());

        System.out.println(
                "HTML SAVED AT: " + fixtureFile.toAbsolutePath()
        );

        Document document = Jsoup.parse(response.body(), url);

        System.out.println("\nPAGE TITLE:");
        System.out.println(document.title());

        Element description =
                document.selectFirst("meta[name=description]");

        System.out.println("\nMETA DESCRIPTION:");
        System.out.println(
                description != null
                        ? description.attr("content")
                        : "Not found"
        );

        Elements scripts = document.select("script");

        boolean productDataFound = false;

        System.out.println("\nPRODUCT DATA:");

        for (Element script : scripts) {

            String content = script.data();

            if (content.isBlank()) {
                content = script.html();
            }

            int index = content.indexOf("window.product_data");

            if (index >= 0) {

                productDataFound = true;

                System.out.println(
                        content.substring(
                                index,
                                Math.min(index + 2000, content.length())
                        )
                );

                break;
            }
        }

        System.out.println(
                "\nPRODUCT DATA FOUND: " + productDataFound
        );

        assertTrue(
                productDataFound,
                "Product data was not found in the HTML."
        );

        System.out.println("\n========== TEST COMPLETED ==========\n");
    }

@Test
void testPriceOyeSearchPage() throws Exception {

    String keyword = "Samsung Galaxy S25 Ultra";

    String searchUrl = "https://priceoye.pk/search?q="
            + java.net.URLEncoder.encode(
                    keyword,
                    java.nio.charset.StandardCharsets.UTF_8
            );

    HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(searchUrl))
            .timeout(Duration.ofSeconds(30))
            .header("User-Agent", "DealixAI/1.0")
            .header("Accept", "text/html")
            .GET()
            .build();

    HttpResponse<String> response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
    );

    System.out.println("\n========== PRICEOYE SEARCH TEST ==========");
    System.out.println("URL: " + searchUrl);
    System.out.println("HTTP STATUS: " + response.statusCode());
    System.out.println("HTML SIZE: " + response.body().length());

    assertEquals(200, response.statusCode());

    Document document = Jsoup.parse(response.body(), searchUrl);

    Elements links = document.select("a[href]");

    java.util.Set<String> productUrls = new java.util.HashSet<>();

    for (Element link : links) {

        String href = link.absUrl("href");

        if (href.startsWith("https://priceoye.pk/")
                && !href.contains("/search")
                && href.split("/").length >= 6) {

            productUrls.add(href);
        }
    }

    System.out.println("PRODUCT LINKS FOUND: " + productUrls.size());

    productUrls.stream()
            .limit(10)
            .forEach(System.out::println);

    System.out.println("========== SEARCH TEST COMPLETED ==========\n");
}
}

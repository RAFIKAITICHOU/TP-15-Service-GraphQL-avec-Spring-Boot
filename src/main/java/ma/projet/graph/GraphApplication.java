package ma.projet.graph;

import ma.projet.graph.entities.Compte;
import ma.projet.graph.entities.TypeCompte;
import ma.projet.graph.repositories.CompteRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@SpringBootApplication
public class GraphApplication {

    public static void main(String[] args) {
        SpringApplication.run(GraphApplication.class, args);
    }

    @Bean
    CommandLineRunner start(CompteRepository compteRepository) {
        return args -> {
            if (compteRepository.count() == 0) {
                compteRepository.save(new Compte(null, Math.random() * 9000, new Date(), TypeCompte.EPARGNE));
                compteRepository.save(new Compte(null, Math.random() * 9000, new Date(), TypeCompte.COURANT));
                compteRepository.save(new Compte(null, Math.random() * 9000, new Date(), TypeCompte.EPARGNE));
            }
        };
    }

    @Bean
    Converter<String, Date> stringToDateConverter() {
        return new Converter<>() {
            private final List<String> patterns = List.of("yyyy-MM-dd", "yyyy/MM/dd");

            @Override
            public Date convert(String source) {
                if (source == null || source.isBlank()) {
                    return null;
                }
                for (String pattern : patterns) {
                    try {
                        SimpleDateFormat sdf = new SimpleDateFormat(pattern);
                        sdf.setLenient(false);
                        return new java.sql.Date(sdf.parse(source.trim()).getTime());
                    } catch (ParseException ignored) {
                    }
                }
                throw new IllegalArgumentException("Format de date invalide : " + source + " (attendu yyyy-MM-dd ou yyyy/MM/dd)");
            }
        };
    }
}

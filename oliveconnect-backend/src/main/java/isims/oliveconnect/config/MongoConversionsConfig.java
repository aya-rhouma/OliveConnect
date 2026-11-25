package isims.oliveconnect.config;

import isims.oliveconnect.entity.enums.Priority;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

/**
 * Conversions MongoDB communes. Un seul bean MongoCustomConversions est pris en compte par
 * Spring Boot : les autres lots ajoutent leurs convertisseurs dans la liste ci-dessous.
 */
@Configuration
public class MongoConversionsConfig {

    @Bean
    public MongoCustomConversions mongoCustomConversions() {
        return new MongoCustomConversions(List.of(
                new PriorityToRank(), new RankToPriority(),
                new LocalDateToUtcDate(), new UtcDateToLocalDate()));
    }

    /** Priorité stockée en rang 1..3 pour que l'index {status, priority, desiredDate} trie dans l'ordre métier. */
    @WritingConverter
    static class PriorityToRank implements Converter<Priority, Integer> {
        @Override
        public Integer convert(Priority source) {
            return source.rank();
        }
    }

    @ReadingConverter
    static class RankToPriority implements Converter<Integer, Priority> {
        @Override
        public Priority convert(Integer source) {
            return Priority.fromRank(source);
        }
    }

    /**
     * Une date sans heure (date souhaitée, date de tournée) est stockée à minuit UTC, comme dans les
     * scripts de démo. Sans ce convertisseur, Spring utiliserait le fuseau du serveur et la date
     * stockée pourrait glisser d'un jour.
     */
    @WritingConverter
    static class LocalDateToUtcDate implements Converter<LocalDate, Date> {
        @Override
        public Date convert(LocalDate source) {
            return Date.from(source.atStartOfDay(ZoneOffset.UTC).toInstant());
        }
    }

    @ReadingConverter
    static class UtcDateToLocalDate implements Converter<Date, LocalDate> {
        @Override
        public LocalDate convert(Date source) {
            return source.toInstant().atOffset(ZoneOffset.UTC).toLocalDate();
        }
    }
}

package chronos.tech.application.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Component
public class InscricaoExternaEmailTemplateRenderer {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final String template;

    public InscricaoExternaEmailTemplateRenderer() {
        try (var input = new ClassPathResource("templates/email/inscricao-confirmada.html").getInputStream()) {
            this.template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível carregar o template de confirmação de inscrição", exception);
        }
    }

    public String render(String nome, String titulo, LocalDate data, LocalTime hora,
                         String local) {
        return template
                .replace("{{nome}}", escape(nome))
                .replace("{{titulo}}", escape(titulo))
                .replace("{{data}}", data.format(DATA))
                .replace("{{hora}}", hora.format(HORA))
                .replace("{{local}}", escape(valorOu(local, "A confirmar")));
    }

    private String escape(String value) {
        return HtmlUtils.htmlEscape(valorOu(value, ""));
    }

    private String valorOu(String valor, String padrao) {
        return valor == null || valor.isBlank() ? padrao : valor;
    }
}

package chronos.tech.ServiceTest;

import chronos.tech.application.util.ExcelProcessor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ExcelProcessorTest {
    @Test
    void extraiBlocoDeAulaComDataEHorarioNumericos() throws Exception {
        byte[] bytes;
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Cronograma");
            var title = sheet.createRow(0); title.createCell(1).setCellValue("Agenda");
            var header = sheet.createRow(1);
            for (int i = 1; i <= 6; i++) header.createCell(i).setCellValue("Coluna " + i);
            var row = sheet.createRow(2);
            var date = row.createCell(1); date.setCellValue(46100);
            CellStyle dateStyle = workbook.createCellStyle(); dateStyle.setDataFormat(workbook.createDataFormat().getFormat("dd/mm/yyyy")); date.setCellStyle(dateStyle);
            var time = row.createCell(2); time.setCellValue(0.5);
            CellStyle timeStyle = workbook.createCellStyle(); timeStyle.setDataFormat(workbook.createDataFormat().getFormat("hh:mm")); time.setCellStyle(timeStyle);
            row.createCell(3).setCellValue("Turma A");
            row.createCell(4).setCellValue("Álgebra");
            row.createCell(5).setCellValue("Ana");
            row.createCell(6).setCellValue("observação");
            workbook.write(out);
            bytes = out.toByteArray();
        }

        var rows = ExcelProcessor.extrairDados(new MockMultipartFile("file", "grade.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes));

        assertEquals(1, rows.size());
        assertEquals("Turma A", rows.get(0).turma());
        assertEquals("Álgebra", rows.get(0).materia());
        assertEquals("Ana", rows.get(0).professor());
        assertEquals(3, rows.get(0).numeroLinha());
        assertThrows(UnsupportedOperationException.class, () -> rows.add(rows.get(0)));
    }

    @Test
    void rejeitaArquivoAusenteVazioInvalidoECabecalhoAusente() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> ExcelProcessor.extrairDados(null));
        assertThrows(IllegalArgumentException.class, () -> ExcelProcessor.extrairDados(
                new MockMultipartFile("file", new byte[0])));
        assertThrows(IllegalArgumentException.class, () -> ExcelProcessor.extrairDados(
                new MockMultipartFile("file", "dados.txt", "text/plain", "texto sem assinatura".getBytes())));

        byte[] bytes;
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.createSheet("Sem cabeçalho").createRow(0).createCell(0).setCellValue("Título");
            workbook.write(out); bytes = out.toByteArray();
        }
        assertThrows(IllegalArgumentException.class, () -> ExcelProcessor.extrairDados(
                new MockMultipartFile("file", "grade.xlsx", "application/octet-stream", bytes)));
    }
}

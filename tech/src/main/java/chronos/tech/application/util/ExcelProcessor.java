package chronos.tech.application.util;

import chronos.tech.application.dto.importacao.LinhaPlanilhaDTO;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.PushbackInputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ExcelProcessor {
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_DATA_ROWS = 10_000;
    private static final int MAX_COLUMNS = 1_024;
    private static final long MAX_UNCOMPRESSED_ENTRY_BYTES = 10L * 1024 * 1024;

    static {
        ZipSecureFile.setMinInflateRatio(0.01d);
        ZipSecureFile.setMaxEntrySize(MAX_UNCOMPRESSED_ENTRY_BYTES);
        ZipSecureFile.setMaxTextSize(MAX_UNCOMPRESSED_ENTRY_BYTES);
    }

    public static List<LinhaPlanilhaDTO> extrairDados(MultipartFile file) throws Exception {
        validateFile(file);
        List<LinhaPlanilhaDTO> linhas = new ArrayList<>();

        try (InputStream input = new PushbackInputStream(file.getInputStream(), 8)) {
            validateExcelSignature((PushbackInputStream) input);
            try (Workbook workbook = WorkbookFactory.create(input)) {
                if (workbook.getNumberOfSheets() == 0) {
                    throw new IllegalArgumentException("A planilha não contém abas.");
                }

                Sheet sheet = workbook.getSheetAt(0);
                if (sheet.getLastRowNum() > MAX_DATA_ROWS + 1) {
                    throw new IllegalArgumentException("A planilha excede o limite de 10.000 linhas.");
                }

                Row header = sheet.getRow(1);
                if (header == null || header.getLastCellNum() < 2) {
                    throw new IllegalArgumentException("A planilha não contém o cabeçalho esperado.");
                }
                if (header.getLastCellNum() > MAX_COLUMNS) {
                    throw new IllegalArgumentException("A planilha excede o limite de 1.024 colunas.");
                }

                extractRows(sheet, header.getLastCellNum(), linhas);
            }
        }
        return Collections.unmodifiableList(linhas);
    }

    private static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Envie um arquivo Excel não vazio.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("O arquivo Excel excede o limite de 10 MB.");
        }
    }

    private static void validateExcelSignature(PushbackInputStream input) throws Exception {
        byte[] signature = input.readNBytes(8);
        input.unread(signature);

        boolean xlsx = signature.length >= 4 && signature[0] == 'P' && signature[1] == 'K'
                && signature[2] == 3 && signature[3] == 4;
        boolean xls = signature.length >= 8
                && (signature[0] & 0xff) == 0xd0 && (signature[1] & 0xff) == 0xcf
                && (signature[2] & 0xff) == 0x11 && (signature[3] & 0xff) == 0xe0
                && (signature[4] & 0xff) == 0xa1 && (signature[5] & 0xff) == 0xb1
                && (signature[6] & 0xff) == 0x1a && (signature[7] & 0xff) == 0xe1;
        if (!xlsx && !xls) {
            throw new IllegalArgumentException("O arquivo enviado não está no formato Excel XLS ou XLSX.");
        }
    }

    private static void extractRows(Sheet sheet, int lastCell, List<LinhaPlanilhaDTO> linhas) {
        for (int rowIndex = 2; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) continue;

            for (int colBase = 1; colBase < lastCell; colBase += 6) {
                if (!hasDadosNoBloco(row, colBase)) continue;

                String data = getCelulaString(row.getCell(colBase));
                String horario = getCelulaString(row.getCell(colBase + 1));
                String turma = getCelulaString(row.getCell(colBase + 2));
                String materia = getCelulaString(row.getCell(colBase + 3));
                String professor = getCelulaString(row.getCell(colBase + 4));
                linhas.add(new LinhaPlanilhaDTO(rowIndex + 1, data, horario, materia, professor, turma));
            }
        }
    }

    private static boolean hasDadosNoBloco(Row row, int colBase) {
        Cell celulaData = row.getCell(colBase);
        Cell celulaTurma = row.getCell(colBase + 2);
        return celulaData != null && !getCelulaString(celulaData).isEmpty()
                && celulaTurma != null && !getCelulaString(celulaTurma).isEmpty();
    }

    private static String getCelulaString(Cell cell) {
        if (cell == null) return "";

        if (cell.getCellType() == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(cell)) {
                return new SimpleDateFormat("dd/MM/yyyy").format(cell.getDateCellValue());
            }
            if (cell.getNumericCellValue() < 1.0) {
                return new SimpleDateFormat("HH:mm").format(cell.getDateCellValue());
            }
        }

        cell.setCellType(CellType.STRING);
        return cell.getStringCellValue().trim();
    }
}

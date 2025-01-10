package com.bazaratech.seabaas.util;

import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public class ExcelProcessingUtil {
    public static void convertExcelRows(MultipartFile file) throws IOException {
        try{
            XSSFWorkbook workbook = new XSSFWorkbook(file.getInputStream());
            int sheetIndex = workbook.getActiveSheetIndex();
            XSSFSheet sheetToProcess = workbook.getSheetAt(sheetIndex);


        }catch (IOException e){
            throw new RuntimeException(e);
        }


    }
}

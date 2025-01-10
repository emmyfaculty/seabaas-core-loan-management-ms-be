package com.bazaratech.seabaas.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
@Slf4j
public class ExcelProcessingUtil {
    public static List<Map<String, Object>> convertExcelRows(MultipartFile file) throws IOException {
        if(file.isEmpty()){
            throw new IllegalArgumentException("File is empty, please populate your excel file");
        }
        if(!Objects.requireNonNull(file.getOriginalFilename()).endsWith(".xlsx") && !file.getOriginalFilename().endsWith(".xls")){
            throw new IllegalArgumentException("invalid file format. Please upload a .xlsx or .xls file");
        }
        try{
            XSSFWorkbook workbook = new XSSFWorkbook(file.getInputStream());
            int sheetIndex = workbook.getActiveSheetIndex();
            XSSFSheet sheetToProcess = workbook.getSheetAt(sheetIndex);
            List<String> headers = new ArrayList<>();
            Iterator<Row> rows = sheetToProcess.rowIterator();

            rows.next().forEach(h-> headers.add(h.getStringCellValue()));

            List<Map<String, Object>> rowResult = new ArrayList<>();

            rows.forEachRemaining(row ->{
                Map<String, Object> rowMap = new LinkedHashMap<>();
                for(int i = 0; i < row.getPhysicalNumberOfCells(); i++){
                    rowMap.put(headers.get(i), row.getCell(i).toString());
                }

                rowResult.add(rowMap);
            });

            return rowResult;
        }catch (IOException e){
            log.error("Unable to process file, please try again: "+ e.getMessage());
            throw new RuntimeException("Unable to process file, please try again: "+ e.getMessage());
        }


    }
}

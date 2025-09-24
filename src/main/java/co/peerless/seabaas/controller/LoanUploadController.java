package co.peerless.seabaas.controller;


import co.peerless.seabaas.services.LoanUploadService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;


@Tag(name = "Loan-Upload", description = "Loan Upload APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans-upload")
@Validated
public class LoanUploadController {

    private final LoanUploadService service;

    public LoanUploadController(LoanUploadService service) {
        this.service = service;
    }

    @PostMapping("/upload")
    public ResponseEntity<String> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            service.processFileAsync(file);
            return ResponseEntity.ok("File processing started");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error initiating file processing: " + e.getMessage());
        }
    }
}

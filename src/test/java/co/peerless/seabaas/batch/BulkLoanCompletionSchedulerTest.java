package co.peerless.seabaas.batch;

import co.peerless.seabaas.services.BulkLoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BulkLoanCompletionScheduler Tests")
class BulkLoanCompletionSchedulerTest {

    @Mock
    private BulkLoanService bulkLoanService;

    @InjectMocks
    private BulkLoanCompletionScheduler bulkLoanCompletionScheduler;

    @BeforeEach
    void setUp() {
        // By default, set enabled to true for most tests
        ReflectionTestUtils.setField(bulkLoanCompletionScheduler, "enabled", true);
    }

    @Test
    @DisplayName("Should successfully process approved bulk loans when enabled")
    void processApprovedBulkLoans_Success() {
        // Arrange
        when(bulkLoanService.processApprovedBulkLoans()).thenReturn(5);

        // Act
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, times(1)).processApprovedBulkLoans();
    }

    @Test
    @DisplayName("Should handle zero approved bulk loans")
    void processApprovedBulkLoans_NoLoans() {
        // Arrange
        when(bulkLoanService.processApprovedBulkLoans()).thenReturn(0);

        // Act
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, times(1)).processApprovedBulkLoans();
    }

    @Test
    @DisplayName("Should handle service exceptions gracefully")
    void processApprovedBulkLoans_ServiceException() {
        // Arrange
        when(bulkLoanService.processApprovedBulkLoans())
                .thenThrow(new RuntimeException("Database connection error"));

        // Act - should not throw exception
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, times(1)).processApprovedBulkLoans();
    }

    @Test
    @DisplayName("Should process large number of approved loans")
    void processApprovedBulkLoans_LargeVolume() {
        // Arrange
        when(bulkLoanService.processApprovedBulkLoans()).thenReturn(1000);

        // Act
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, times(1)).processApprovedBulkLoans();
    }

    @Test
    @DisplayName("Should skip execution when job is disabled")
    void processApprovedBulkLoans_Disabled() {
        // Arrange
        ReflectionTestUtils.setField(bulkLoanCompletionScheduler, "enabled", false);

        // Act
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, never()).processApprovedBulkLoans();
    }

    @Test
    @DisplayName("Should execute when job is enabled")
    void processApprovedBulkLoans_Enabled() {
        // Arrange
        ReflectionTestUtils.setField(bulkLoanCompletionScheduler, "enabled", true);
        when(bulkLoanService.processApprovedBulkLoans()).thenReturn(3);

        // Act
        bulkLoanCompletionScheduler.processApprovedBulkLoans();

        // Assert
        verify(bulkLoanService, times(1)).processApprovedBulkLoans();
    }
}

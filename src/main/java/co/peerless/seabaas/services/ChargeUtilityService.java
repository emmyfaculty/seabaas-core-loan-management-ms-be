package co.peerless.seabaas.services;

import co.peerless.seabaas.client.charge.ChargeDetailRetriever;
import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.dto.ChargesTaxesPenaltyDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxWrapperDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.ImpactedLedgerDto;
import co.peerless.seabaas.dto.response.ChargeResponseBodyDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.ChargeAndTaxApplicableType;
import co.peerless.seabaas.enums.LedgerTypeEnum;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;


import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class ChargeUtilityService {

    private final ChargeDetailRetriever chargeDetailRetriever;
    private final ObjectMapper objectMapper;

    public ChargeUtilityService(ChargeDetailRetriever chargeDetailRetriever, ObjectMapper objectMapper) {
        this.chargeDetailRetriever = chargeDetailRetriever;
        this.objectMapper = objectMapper;
    }

    public List<ChargeRequestDto> buildDisbursementCharges(ProductResponseDto productDto) throws JsonProcessingException {

        List<ChargeRequestDto> charges = new ArrayList<>();

        if (productDto == null
                || productDto.getResponseData() == null
                || productDto.getResponseData().getChargeAndTaxResponse() == null
                || productDto.getResponseData().getChargeAndTaxResponse().getChargesTaxesPenalties() == null) {
            return charges;
        }

        String token = CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken());

        List<ChargesTaxesPenaltyDto> entries =
                productDto.getResponseData()
                        .getChargeAndTaxResponse()
                        .getChargesTaxesPenalties();

        for (ChargesTaxesPenaltyDto entry : entries) {

            if (entry.getApplicableType() != ChargeAndTaxApplicableType.Charges) {
                continue;
            }

            if (!AccountEventEnum.Disbursement.name().equalsIgnoreCase(entry.getEvent())) {
                continue;
            }

            String chargeId = entry.getChargeId();
            log.info("Charge id used for disbursement: {}", chargeId);
            if (chargeId == null || chargeId.isBlank()) {
                continue;
            }

            ChargeResponseBodyDto chargeBody =
                    chargeDetailRetriever.retrieveChargeDetails(chargeId, token);

            ChargeRequestDto charge = mapChargeEntity(chargeBody);

            log.info("Charges gotten after mapping: {}", objectMapper.writeValueAsString(charge));
            if (charge != null) {
                charges.add(charge);
            }
        }

        return charges;
    }

    private ChargeRequestDto mapChargeEntity(ChargeResponseBodyDto body) {

        if (body == null || body.getData() == null) {
            return null;
        }

        ChargeResponseBodyDto.ResponseData data = body.getData();

        // ---------------- Charge Values ----------------
        List<ChargeValue> chargeValues = new ArrayList<>();
        if (data.getChargeValue() != null) {
            chargeValues.addAll(data.getChargeValue());
        }

        // ---------------- Taxes (Wrapper -> List) ----------------
        List<ChargeApplicableTaxDto> taxItems = new ArrayList<>();

        if (data.getChargeApplicableTax() != null) {
            for (ChargeResponseBodyDto.ResponseData.ChargeApplicableTaxWrapper taxWrapper : data.getChargeApplicableTax()) {
                if (taxWrapper == null || taxWrapper.getChargeApplicableTaxes() == null) {
                    continue;
                }

                for (ChargeResponseBodyDto.ResponseData.ApplicableTaxCharge taxEntity : taxWrapper.getChargeApplicableTaxes()) {
                    if (taxEntity == null) {
                        continue;
                    }

                    ChargeApplicableTaxDto taxDto = new ChargeApplicableTaxDto();
                    if (taxEntity.getTaxId() != null && !taxEntity.getTaxId().isBlank()) {
                        taxDto.setTaxId(UUID.fromString(taxEntity.getTaxId()));
                    }
                    taxDto.setTaxName(taxEntity.getTaxName());

                    taxItems.add(taxDto);
                }
            }
        }

        List<ChargeApplicableTaxWrapperDto> taxWrappers = new ArrayList<>();
        if (!taxItems.isEmpty()) {
            ChargeApplicableTaxWrapperDto wrapperDto = new ChargeApplicableTaxWrapperDto();
            wrapperDto.setChargeApplicableTaxes(taxItems);
            taxWrappers.add(wrapperDto);
        }

        // ---------------- Impacted Ledgers ----------------
        List<ImpactedLedgerDto> impactedLedgers = new ArrayList<>();

        if (data.getChargeImpactedLedgers() != null) {
            for (ChargeResponseBodyDto.ResponseData.ChargeImpactedLedger ledger : data.getChargeImpactedLedgers()) {
                if (ledger == null) {
                    continue;
                }

                ImpactedLedgerDto ledgerDto = new ImpactedLedgerDto();

                if (ledger.getLedgerId() != null && !ledger.getLedgerId().isBlank()) {
                    ledgerDto.setLedgerId(UUID.fromString(ledger.getLedgerId()));
                }

                ledgerDto.setLedgerName(ledger.getLedgerName());
                ledgerDto.setLedgerCode(ledger.getLedgerCode());
                ledgerDto.setBalanceImpact(ledger.getBalanceImpact());
                ledgerDto.setAllocation(ledger.getAllocation());
                ledgerDto.setCreatedBy(ledger.getCreatedBy());
                ledgerDto.setChargeId(ledger.getChargeId());
                ledgerDto.setCreatedById(ledger.getCreatedById());

                if (ledger.getGlClass() != null && !ledger.getGlClass().isBlank()) {
                    ledgerDto.setGlClass(LedgerTypeEnum.valueOf(ledger.getGlClass()));
                }

                impactedLedgers.add(ledgerDto);
            }
        }

        // ---------------- Final DTO ----------------
        ChargeRequestDto chargeRequest = new ChargeRequestDto();
        chargeRequest.setName(data.getName());
        chargeRequest.setDescription(null); // optional: set if you later add description to DTO
        chargeRequest.setCurrency(data.getCurrency());
        chargeRequest.setCurrencyId(data.getCurrencyId());
        chargeRequest.setAccountingEventType(AccountEventEnum.Disbursement);

        chargeRequest.setChargeValue(chargeValues);
        chargeRequest.setChargeApplicableTaxArray(taxWrappers);
        chargeRequest.setImpactedLedgers(impactedLedgers);

        return chargeRequest;
    }


}

package hoyjugas.Service;

import hoyjugas.DTO.System.SystemConfigCreateDTO;
import hoyjugas.DTO.System.SystemConfigResponseDTO;
import hoyjugas.DTO.System.SystemConfigUpdateDTO;
import hoyjugas.Model.SystemConfig;
import hoyjugas.Repository.SystemConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private final SystemConfigRepository systemConfigRepository;

    @Transactional
    public SystemConfig updateConfig(SystemConfigUpdateDTO dto) {

        SystemConfig config = systemConfigRepository.findById(1)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Configuración no encontrada"
                ));
        updateEntity(config, dto);
        return systemConfigRepository.save(config);
    }

    @Transactional
    public SystemConfig createConfig(SystemConfigCreateDTO dto) {
        SystemConfig config = toEntity(dto);
        return systemConfigRepository.save(config);
    }


    public SystemConfigResponseDTO getConfig() {
        return SystemConfigResponseDTO.fromEntity(systemConfigRepository.findById(1).orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Configuración no encontrada")));
    }

    private SystemConfig toEntity(SystemConfigCreateDTO dto) {
        SystemConfig config = new SystemConfig();

        config.setCancellationHoursLimit(dto.getCancellationHoursLimit());
        config.setReminderHoursBeforeBooking(dto.getReminderHoursBeforeBooking());
        config.setTermsAndConditions(dto.getTermsAndConditions());
        config.setRecurringMonthsAhead(dto.getRecurringMonthsAhead());
        config.setRecurringInitialDepositTurns(dto.getRecurringInitialDepositTurns());
        config.setMaxRecurringCancellations(dto.getMaxRecurringCancellations());
        config.setRecurringDepositMultiplier(dto.getRecurringDepositMultiplier());
        config.setSportsComplexName(dto.getSportsComplexName());
        config.setAddress(dto.getAddress());
        config.setOnVacation(dto.isOnVacation());
        return config;
    }

    private void updateEntity(SystemConfig config, SystemConfigUpdateDTO dto) {
        config.setCancellationHoursLimit(dto.getCancellationHoursLimit());
        config.setReminderHoursBeforeBooking(dto.getReminderHoursBeforeBooking());
        config.setTermsAndConditions(dto.getTermsAndConditions());
        config.setRecurringMonthsAhead(dto.getRecurringMonthsAhead());
        config.setRecurringInitialDepositTurns(dto.getRecurringInitialDepositTurns());
        config.setMaxRecurringCancellations(dto.getMaxRecurringCancellations());
        config.setRecurringDepositMultiplier(dto.getRecurringDepositMultiplier());
        config.setOnVacation(dto.isOnVacation());
    }

    public String getTermsAndConditions() {
        return systemConfigRepository.findById(1)
                .map(SystemConfig::getTermsAndConditions)
                .orElse("");
    }

    public boolean isOnVacation() {
        return systemConfigRepository.findById(1)
                .map(SystemConfig::isOnVacation)
                .orElse(false);
    }
}
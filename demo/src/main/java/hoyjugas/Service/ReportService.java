package hoyjugas.Service;

import hoyjugas.DTO.Expense.ExpenseResponseDTO;
import hoyjugas.DTO.Inventory.InventoryItemResponseDTO;
import hoyjugas.DTO.Product.ProductDetailDTO;
import hoyjugas.DTO.Report.ReportRequestDTO;
import hoyjugas.DTO.Report.ReportTable;
import hoyjugas.Enum.Role;
import hoyjugas.Model.Supplier;
import hoyjugas.Model.User;
import hoyjugas.Repository.CategoryRepository;
import hoyjugas.Repository.ExpenseConceptRepository;
import hoyjugas.Repository.ExpenseRepository;
import hoyjugas.Repository.ProductRepository;
import hoyjugas.Repository.SupplierRepository;
import hoyjugas.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static hoyjugas.Service.FormatUtils.formatAmount;
import static hoyjugas.Service.FormatUtils.formatEnum;

/**
 * Arma los datos de cada listado una sola vez; el formato (PDF o Excel) se resuelve despues.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseConceptRepository expenseConceptRepository;
    private final InventoryService inventoryService;
    private final CategoryService categoryService;

    public ReportTable clients(ReportRequestDTO dto) {
        Boolean enabled = dto.getEnabled();
        List<User> users = enabled == null
                ? userRepository.findByRole(Role.USER)
                : userRepository.findByRoleAndEnabled(Role.USER, enabled);
        List<List<String>> rows = users.stream()
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> List.of(
                        u.getName(),
                        u.getEmail(),
                        orDash(u.getPhone()),
                        orDash(u.getDni()),
                        u.isEnabled() ? "Activo" : "Dado de baja"))
                .toList();
        return new ReportTable("Listado de clientes", enabledFilter(enabled),
                List.of("Nombre", "Email", "Teléfono", "DNI", "Estado"), rows, null);
    }

    public ReportTable employees(ReportRequestDTO dto) {
        Boolean enabled = dto.getEnabled();
        List<List<String>> rows = userRepository.findByRoleIn(List.of(Role.EMPLOYEE, Role.ADMIN)).stream()
                .filter(u -> enabled == null || u.isEnabled() == enabled)
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> List.of(
                        u.getName(),
                        u.getEmail(),
                        orDash(u.getPhone()),
                        u.getRole() == Role.ADMIN ? "Administrador" : "Empleado",
                        u.isEnabled() ? "Activo" : "Dado de baja"))
                .toList();
        return new ReportTable("Listado de empleados", enabledFilter(enabled),
                List.of("Nombre", "Email", "Teléfono", "Rol", "Estado"), rows, null);
    }

    public ReportTable products(ReportRequestDTO dto) {
        // Sin paginar: el listado imprime todo lo que cumpla los filtros (la query ya ordena por nombre)
        List<ProductDetailDTO> products = productRepository.findAllWithFilters(
                        dto.getCategoryId(),
                        dto.getSupplierId(),
                        blankToNull(dto.getSearch()),
                        dto.getLowStock(),
                        dto.getIsActive(),
                        PageRequest.of(0, Integer.MAX_VALUE))
                .map(ProductDetailDTO::fromEntity)
                .getContent();
        List<List<String>> rows = products.stream()
                .map(p -> List.of(
                        orDash(p.getInternalCode()),
                        orDash(p.getBarcode()),
                        p.getName(),
                        orDash(p.getCategoryName()),
                        orDash(p.getSupplierName()),
                        money(p.getCost()),
                        money(p.getSalePrice()),
                        String.valueOf(p.getStock()),
                        String.valueOf(p.getMinimumStock()),
                        Boolean.TRUE.equals(p.getIsActive()) ? "Activo" : "Inactivo"))
                .toList();
        List<String> filters = new ArrayList<>();
        if (dto.getCategoryId() != null) {
            categoryRepository.findById(dto.getCategoryId())
                    .ifPresent(c -> filters.add("Rubro: " + c.getName()));
        }
        if (dto.getSupplierId() != null) {
            supplierRepository.findById(dto.getSupplierId())
                    .ifPresent(s -> filters.add("Proveedor: " + s.getName()));
        }
        if (blankToNull(dto.getSearch()) != null) {
            filters.add("Búsqueda: " + dto.getSearch().trim());
        }
        if (Boolean.TRUE.equals(dto.getLowStock())) {
            filters.add("Solo stock bajo");
        }
        activeFilter(dto.getIsActive(), filters);
        return new ReportTable("Listado de productos", describe(filters),
                List.of("Código", "Cód. barras", "Producto", "Rubro", "Proveedor", "Costo", "Precio", "Stock", "Mínimo", "Estado"),
                rows, null);
    }

    public ReportTable inventory(ReportRequestDTO dto) {
        List<List<String>> rows = inventoryService.getAll().stream()
                .filter(i -> dto.getIsActive() == null || dto.getIsActive().equals(i.getIsActive()))
                .filter(i -> !Boolean.TRUE.equals(dto.getLowStock()) || Boolean.TRUE.equals(i.getLowStock()))
                .sorted(Comparator.comparing(InventoryItemResponseDTO::getName, String.CASE_INSENSITIVE_ORDER))
                .map(i -> List.of(
                        i.getName(),
                        orDash(i.getCategoryName()),
                        orDash(i.getDescription()),
                        String.valueOf(i.getQuantity()),
                        String.valueOf(i.getMinimumQuantity()),
                        Boolean.TRUE.equals(i.getIsActive()) ? "Activo" : "Inactivo"))
                .toList();
        List<String> filters = new ArrayList<>();
        if (Boolean.TRUE.equals(dto.getLowStock())) {
            filters.add("Solo stock bajo");
        }
        activeFilter(dto.getIsActive(), filters);
        return new ReportTable("Listado de inventario", describe(filters),
                List.of("Item", "Rubro", "Descripción", "Cantidad", "Mínimo", "Estado"), rows, null);
    }

    public ReportTable suppliers(ReportRequestDTO dto) {
        List<List<String>> rows = supplierRepository.findAll().stream()
                .filter(s -> dto.getIsActive() == null || dto.getIsActive().equals(s.getIsActive()))
                .sorted(Comparator.comparing(Supplier::getName, String.CASE_INSENSITIVE_ORDER))
                .map(s -> List.of(
                        orDash(s.getSupplierNumber()),
                        s.getName(),
                        arPhone(s.getPhone()),
                        orDash(s.getCuit()),
                        orDash(s.getBank()),
                        s.getCategory() != null ? s.getCategory().getName() : "-",
                        Boolean.TRUE.equals(s.getIsActive()) ? "Activo" : "Inactivo"))
                .toList();
        List<String> filters = new ArrayList<>();
        activeFilter(dto.getIsActive(), filters);
        return new ReportTable("Listado de proveedores", describe(filters),
                List.of("N°", "Proveedor", "Teléfono", "CUIT", "Banco", "Rubro", "Estado"), rows, null);
    }

    public ReportTable categories(ReportRequestDTO dto) {
        List<List<String>> rows = categoryService.getAll().stream()
                .filter(c -> dto.getIsActive() == null || dto.getIsActive().equals(c.getIsActive()))
                .sorted(Comparator.comparing(c -> c.getName(), String.CASE_INSENSITIVE_ORDER))
                .map(c -> List.of(
                        orDash(c.getCode()),
                        c.getName(),
                        Boolean.TRUE.equals(c.getIsActive()) ? "Activo" : "Inactivo"))
                .toList();
        List<String> filters = new ArrayList<>();
        activeFilter(dto.getIsActive(), filters);
        return new ReportTable("Listado de rubros", describe(filters),
                List.of("Código", "Rubro", "Estado"), rows, null);
    }

    public ReportTable expenses(ReportRequestDTO dto) {
        List<ExpenseResponseDTO> expenses = expenseRepository.findAllWithFilters(
                        dto.getConceptId(),
                        dto.getSupplierId(),
                        dto.getDateFrom(),
                        dto.getDateTo(),
                        PageRequest.of(0, Integer.MAX_VALUE))
                .map(ExpenseResponseDTO::fromEntity)
                .getContent();
        List<List<String>> rows = expenses.stream()
                .map(e -> List.of(
                        orDash(e.getMovementNumber()),
                        e.getDate().format(DATE_TIME),
                        e.getConceptName(),
                        orDash(e.getSupplierName()),
                        orDash(e.getDetail()),
                        orDash(e.getVoucher()),
                        formatEnum(e.getPaymentMethod()),
                        e.getRegisteredByName(),
                        money(e.getAmount())))
                .toList();
        BigDecimal total = expenses.stream()
                .map(ExpenseResponseDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<String> totalRow = new ArrayList<>(java.util.Collections.nCopies(9, ""));
        totalRow.set(7, "TOTAL");
        totalRow.set(8, money(total));
        List<String> filters = new ArrayList<>();
        if (dto.getDateFrom() != null) {
            filters.add("Desde: " + dto.getDateFrom().format(DATE));
        }
        if (dto.getDateTo() != null) {
            filters.add("Hasta: " + dto.getDateTo().format(DATE));
        }
        if (dto.getConceptId() != null) {
            expenseConceptRepository.findById(dto.getConceptId())
                    .ifPresent(c -> filters.add("Concepto: " + c.getName()));
        }
        if (dto.getSupplierId() != null) {
            supplierRepository.findById(dto.getSupplierId())
                    .ifPresent(s -> filters.add("Proveedor: " + s.getName()));
        }
        return new ReportTable("Listado de gastos", describe(filters),
                List.of("N°", "Fecha", "Concepto", "Proveedor", "Detalle", "Comprobante", "Medio de pago", "Registró", "Monto"),
                rows, expenses.isEmpty() ? null : totalRow);
    }

    private static String enabledFilter(Boolean enabled) {
        if (enabled == null) {
            return "Sin filtros";
        }
        return enabled ? "Solo activos" : "Solo dados de baja";
    }

    private static void activeFilter(Boolean isActive, List<String> filters) {
        if (isActive != null) {
            filters.add(isActive ? "Solo activos" : "Solo inactivos");
        }
    }

    private static String describe(List<String> filters) {
        return filters.isEmpty() ? "Sin filtros" : String.join(" | ", filters);
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    // Los telefonos de proveedores se guardan sin prefijo (el +549 se agrega recien en el link de WhatsApp);
    // en el listado se muestran con el mismo formato que los de clientes y empleados
    private static String arPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return "-";
        }
        String trimmed = phone.trim();
        return trimmed.startsWith("+") ? trimmed : "+549" + trimmed;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String money(BigDecimal value) {
        return value == null ? "-" : "$" + formatAmount(value);
    }
}

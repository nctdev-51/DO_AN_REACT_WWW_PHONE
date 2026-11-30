package iuh.fit.www_phone_ver1.controller.store;

import iuh.fit.www_phone_ver1.dto.location.LocationDto;
import iuh.fit.www_phone_ver1.dto.location.WardDto;
import iuh.fit.www_phone_ver1.service.order.AddressDirectory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/locations")
@Tag(name = "Locations", description = "Danh mục tỉnh/thành và phường/xã")
public class AddressDirectoryController {
  private final AddressDirectory directory;

  public AddressDirectoryController(AddressDirectory directory) {
    this.directory = directory;
  }

  @GetMapping("/provinces")
  @Operation(summary = "Danh sách tỉnh/thành")
  public List<LocationDto> provinces() {
    return directory.provinces().stream()
        .map(p -> new LocationDto(p.code(), p.name()))
        .toList();
  }

  @GetMapping("/wards")
  @Operation(summary = "Danh sách phường/xã theo tỉnh/thành")
  public List<WardDto> wards(@RequestParam String provinceCode) {
    return directory.wards(provinceCode).stream()
        .map(w -> new WardDto(w.code(), w.name()))
        .toList();
  }
}

package ip91.chui.oleh.service;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class OwnedChildIds {
  private OwnedChildIds() {}

  static void requireMatching(Long suppliedId, Long existingId, Supplier<? extends RuntimeException> error) {
    if (suppliedId != null && !Objects.equals(suppliedId, existingId)) {
      throw error.get();
    }
  }

  static <T> void requireMatching(Collection<T> supplied, Collection<T> existing, Function<T, Long> getId,
      Supplier<? extends RuntimeException> error) {
    if (supplied == null) {
      return;
    }
    Set<Long> existingIds = existing == null ? Set.of()
        : existing.stream().map(getId).collect(Collectors.toSet());
    for (T child : supplied) {
      Long id = getId.apply(child);
      if (id != null && !existingIds.contains(id)) {
        throw error.get();
      }
    }
  }
}

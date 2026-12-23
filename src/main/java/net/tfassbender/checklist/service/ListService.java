package net.tfassbender.checklist.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import net.tfassbender.checklist.dto.CheckListSummary;
import net.tfassbender.checklist.error.ApiException;
import net.tfassbender.checklist.error.ErrorCode;
import net.tfassbender.checklist.model.CheckList;
import net.tfassbender.checklist.model.CheckListItem;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class ListService {

    @Inject
    FileStorageService storageService;

    @Inject
    UserLocks userLocks;

    public List<CheckListSummary> getAllLists(String username) {
        return storageService.loadAllLists(username).stream()
                .map(CheckListSummary::fromCheckList)
                .sorted(Comparator.comparing(CheckListSummary::updatedAt).reversed())
                .collect(Collectors.toList());
    }

    public CheckList createList(String username, String name) {
        String trimmedName = requireListName(name);

        return userLocks.withLock(username, () -> {
            requireUniqueListName(username, trimmedName, null);
            CheckList list = new CheckList(trimmedName);
            save(username, list);
            return list;
        });
    }

    public CheckList getList(String username, String listId) {
        return storageService.loadList(username, listId)
                .orElseThrow(() -> new ApiException(ErrorCode.LIST_NOT_FOUND, "List not found"));
    }

    public CheckList updateList(String username, String listId, String name, String notes) {
        return changeList(username, listId, list -> {
            if (name != null) {
                String trimmedName = requireListName(name);
                requireUniqueListName(username, trimmedName, listId);
                list.setName(trimmedName);
            }
            if (notes != null) {
                list.setNotes(notes);
            }
            save(username, list);
            return list;
        });
    }

    public void deleteList(String username, String listId) {
        boolean deleted = userLocks.withLock(username, () -> storageService.deleteList(username, listId));
        if (!deleted) {
            throw new ApiException(ErrorCode.LIST_NOT_FOUND, "List not found");
        }
    }

    public CheckList resetList(String username, String listId) {
        return changeList(username, listId, list -> {
            uncheckAllItems(list);
            save(username, list);
            return list;
        });
    }

    public CheckList activateList(String username, String listId) {
        return changeList(username, listId, list -> {
            // Idempotent: only update if not already active
            if (!list.isActive()) {
                list.setActive(true);
                save(username, list);
            }
            return list;
        });
    }

    public CheckList deactivateList(String username, String listId) {
        return changeList(username, listId, list -> {
            // Idempotent: only update if not already inactive
            if (list.isActive()) {
                list.setActive(false);
                uncheckAllItems(list);
                save(username, list);
            }
            return list;
        });
    }

    public CheckListItem addItem(String username, String listId, String description) {
        String trimmedDescription = requireDescription(description);

        return changeList(username, listId, list -> {
            int maxIndex = list.getItems().stream()
                    .mapToInt(CheckListItem::getOrderIndex)
                    .max()
                    .orElse(-1);
            CheckListItem item = new CheckListItem(trimmedDescription, maxIndex + 1);
            list.getItems().add(item);
            save(username, list);
            return item;
        });
    }

    public CheckListItem updateItem(String username, String listId, String itemId, String description, Boolean checked) {
        return changeList(username, listId, list -> {
            CheckListItem item = list.getItems().stream()
                    .filter(i -> i.getId().equals(itemId))
                    .findFirst()
                    .orElseThrow(ListService::itemNotFound);
            if (description != null) {
                item.setDescription(requireDescription(description));
            }
            if (checked != null) {
                item.setChecked(checked);
            }
            save(username, list);
            return item;
        });
    }

    public void deleteItem(String username, String listId, String itemId) {
        changeList(username, listId, list -> {
            if (!list.getItems().removeIf(item -> item.getId().equals(itemId))) {
                throw itemNotFound();
            }
            save(username, list);
            return list;
        });
    }

    public CheckList reorderItems(String username, String listId, List<String> itemIds) {
        return changeList(username, listId, list -> {
            Map<String, CheckListItem> itemMap = list.getItems().stream()
                    .collect(Collectors.toMap(CheckListItem::getId, Function.identity()));

            for (int i = 0; i < itemIds.size(); i++) {
                CheckListItem item = itemMap.get(itemIds.get(i));
                if (item != null) {
                    item.setOrderIndex(i);
                }
            }

            list.getItems().sort(Comparator.comparingInt(CheckListItem::getOrderIndex));
            save(username, list);
            return list;
        });
    }

    /** Loads the list and changes it while no other request can change the user's lists. */
    private <T> T changeList(String username, String listId, Function<CheckList, T> change) {
        return userLocks.withLock(username, () -> change.apply(getList(username, listId)));
    }

    private void save(String username, CheckList list) {
        list.touch();
        try {
            storageService.saveList(username, list);
        } catch (IOException e) {
            throw new ApiException(ErrorCode.STORAGE_FAILED, "Failed to save list", e);
        }
    }

    private static void uncheckAllItems(CheckList list) {
        list.getItems().forEach(item -> item.setChecked(false));
    }

    private static String requireListName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(ErrorCode.LIST_NAME_REQUIRED, "List name is required");
        }
        return name.trim();
    }

    private void requireUniqueListName(String username, String name, String excludeId) {
        boolean exists = storageService.loadAllLists(username).stream()
                .filter(list -> !list.getId().equals(excludeId))
                .anyMatch(list -> list.getName().equalsIgnoreCase(name));
        if (exists) {
            throw new ApiException(ErrorCode.LIST_NAME_EXISTS, "A list with this name already exists");
        }
    }

    private static String requireDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new ApiException(ErrorCode.ITEM_DESCRIPTION_REQUIRED, "Item description is required");
        }
        return description.trim();
    }

    private static ApiException itemNotFound() {
        return new ApiException(ErrorCode.ITEM_NOT_FOUND, "Item not found");
    }
}

package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.model.OperationMethod;
import no.maddin.oasbuddy.core.model.Operation;
import no.maddin.oasbuddy.core.model.PathItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Removing a path or a single operation, shared by the path list, the path editor and the
 * operation editor.
 */
public final class PathRemoval {

    private PathRemoval() {
    }

    public static void removePath(OasDocument document, String path,
                                  RemovalConfirmation confirmation, Runnable onRemoved) {
        if (!document.getPaths().pathNames().contains(path)) {
            return;
        }
        // a path whose value is not an object is still removable; it just takes no operations with it
        PathItem pathItem = document.getPaths().getPathItem(path);
        String details = pathItem == null ? "It has no operations." : describeOperations(pathItem);
        if (!confirmation.confirm("Remove path \"" + path + "\"?", details)) {
            return;
        }
        document.getPaths().removePath(path);
        onRemoved.run();
    }

    /** Removes a fixed-field operation or a custom one (OAS 3.2 {@code additionalOperations}) alike. */
    public static void removeOperation(OasDocument document, String path, OperationMethod method,
                                       RemovalConfirmation confirmation, Runnable onRemoved) {
        PathItem pathItem = document.getPaths().getPathItem(path);
        Operation operation = pathItem == null ? null : pathItem.allOperations().get(method);
        if (operation == null) {
            return;
        }
        if (!confirmation.confirm("Remove " + method.label() + " " + path + "?", describe(operation))) {
            return;
        }
        pathItem.removeOperation(method);
        onRemoved.run();
    }

    /** The dialog's body text for a path: the operations that would go with it. */
    static String describeOperations(PathItem pathItem) {
        Map<OperationMethod, Operation> operations = pathItem.allOperations();
        if (operations.isEmpty()) {
            return "It has no operations.";
        }
        List<String> lines = new ArrayList<>();
        operations.forEach((method, operation) -> lines.add(label(method, operation)));
        return "It also removes these operations:\n  " + String.join("\n  ", lines);
    }

    /** How one operation is named in the UI: its id and summary, as far as either is set. */
    static String describe(Operation operation) {
        List<String> parts = new ArrayList<>();
        if (operation.getOperationId() != null) {
            parts.add(operation.getOperationId());
        }
        if (operation.getSummary() != null) {
            parts.add(operation.getSummary());
        }
        return String.join(" — ", parts);
    }

    /** How an operation appears in a list: the method plus its id, or its summary as a fallback. */
    static String label(OperationMethod method, Operation operation) {
        String name = operation.getOperationId() != null ? operation.getOperationId() : operation.getSummary();
        return name == null || name.isBlank() ? method.label() : method.label() + " — " + name;
    }
}

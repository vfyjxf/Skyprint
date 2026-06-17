package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.neoforge.BlueprintDevelopmentLibrary;

import java.util.List;

public final class ClientBlueprintLibrary {
    private final List<BlueprintDocument> documents;

    public ClientBlueprintLibrary(List<BlueprintDocument> documents) {
        this.documents = List.copyOf(documents);
    }

    public static ClientBlueprintLibrary developmentDefaults() {
        return new ClientBlueprintLibrary(BlueprintDevelopmentLibrary.documents());
    }

    public List<BlueprintDocument> documents() {
        return documents;
    }

    public BlueprintDocument first() {
        if (documents.isEmpty()) {
            throw new IllegalStateException("Blueprint library is empty");
        }
        return documents.getFirst();
    }
}

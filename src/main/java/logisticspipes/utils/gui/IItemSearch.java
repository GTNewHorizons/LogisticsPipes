package logisticspipes.utils.gui;

import logisticspipes.utils.item.ItemIdentifier;

public interface IItemSearch {

    boolean itemSearched(ItemIdentifier item);

    default boolean isSearching() {
        return false;
    }
}

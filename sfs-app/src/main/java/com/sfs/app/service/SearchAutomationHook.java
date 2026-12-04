package com.sfs.app.service;

public interface SearchAutomationHook {

    void onSearched(String objectId, boolean exactLookup);
}

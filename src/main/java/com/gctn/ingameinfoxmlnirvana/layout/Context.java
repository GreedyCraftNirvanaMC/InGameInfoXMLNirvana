package com.gctn.ingameinfoxmlnirvana.layout;

import java.util.List;

public interface Context {
    String tag(String name);
    String itemQuantity(String id, int damage);
    String translation(String key);
    String file(String name);
    String icon(List<String> args);
}

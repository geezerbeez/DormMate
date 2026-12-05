package com.itismob.s02.group9.mco.dormmate;

public class Interest {
    private final long id;
    private final String name;
    private final String category;

    public Interest(String name, String category) {
        this(-1, name, category);
    }

    public Interest(long id, String name, String category) {
        this.id = id;
        this.name = name;
        this.category = category;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public boolean matchesSearch(String query) {
        return name.contains(query) || category.equalsIgnoreCase(query);
    }
}

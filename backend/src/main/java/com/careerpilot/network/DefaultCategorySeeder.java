package com.careerpilot.network;

import com.careerpilot.common.UserRegisteredEvent;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Her yeni kullanıcıya varsayılan network kategorilerini (eskiden global seed) kendi adına açar. */
@Component
public class DefaultCategorySeeder {

    static final List<String> DEFAULT_NAMES = List.of(
            "University Alumni",
            "Former Colleagues & Internship Contacts",
            "Personal Connections",
            "Industry Professionals & Recruiters",
            "Education & Events");

    private final CategoryRepository categoryRepository;

    public DefaultCategorySeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @EventListener
    public void on(UserRegisteredEvent event) {
        for (String name : DEFAULT_NAMES) {
            Category category = new Category();
            category.setOwnerId(event.userId());
            category.setName(name);
            categoryRepository.save(category);
        }
    }
}

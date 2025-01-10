package com.bazaratech.seabaas.util;

import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

@Component
public class SpringContext implements ApplicationContextAware {
    private static ApplicationContext context;
    @Override
    public void setApplicationContext(@NotNull ApplicationContext applicationContext){
        context = applicationContext;
    }
    public static <T> T getBean(Class<T> beanClass){
        return context.getBean(beanClass);
    }
}

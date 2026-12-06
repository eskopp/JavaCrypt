package javacrypt;

import java.lang.reflect.Constructor;

/** Creates a command from its fully qualified class name. */
public class RunnableFactory {
    public RunnableInterface getInstance(String className) throws Exception {
        Class<?> cls = Class.forName(className);
        
        Constructor<?> constructor = cls.getDeclaredConstructor();
        
        return (RunnableInterface) constructor.newInstance();
    }
}

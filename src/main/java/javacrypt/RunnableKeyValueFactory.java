package javacrypt;

import java.util.HashMap;
import java.util.Map;

/** Creates commands from the command-line switch via a switch-to-class-name mapping. */
public class RunnableKeyValueFactory extends RunnableFactory {
    private final Map<String, String> key2ClassNameMap;

    public RunnableKeyValueFactory(String[][] args) {
        key2ClassNameMap = new HashMap<>();

        if (args != null) {
            for (String[] keywordToClassName : args) {
                String keyword = keywordToClassName[0];
                String className = keywordToClassName[1];

                key2ClassNameMap.put(keyword, className);
            }
        }
    }

    public RunnableInterface getInstanceFromKey(String keyword) throws Exception {
        RunnableInterface runnableInterface = null;

        String className = getClassNameOfKey(keyword);
        if (className != null) {
            runnableInterface = getInstance(className);
        }
        return runnableInterface;
    }

    public String getClassNameOfKey(String keyword) {
        if (containsKey(keyword)) {
            return key2ClassNameMap.get(keyword);
        }
        return null;
    }

    public boolean containsKey(String keyword) {
        return keyword != null && key2ClassNameMap.containsKey(keyword);
    }
}

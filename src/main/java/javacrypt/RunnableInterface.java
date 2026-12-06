package javacrypt;

import java.util.List;

/** A command that can be started from the command line. */
public interface RunnableInterface {
    void run(List<String> args) throws Exception;
}

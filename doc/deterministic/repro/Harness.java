import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Compiles Verona.scala and Knot.scala into <out>, as a build tool does: in a JVM which is
 *  compiling other sources on other threads at the same time.
 *
 *  Usage: java -cp <compiler classpath> Harness.java <out> [<compiler option>...]
 */
public class Harness {
  static String noise(int group) {
    StringBuilder source = new StringBuilder("package noise" + group + "\n\nobject Noise" + group + ":\n");
    for (int i = 0; i < 60; i++)
      source.append("  def member").append(group).append('x').append(i)
            .append("(value").append(i).append(": Int): Int = value").append(i).append(" + ").append(group).append('\n');
    return source.toString();
  }

  static boolean compile(Path out, List<String> options, String... sources) throws Exception {
    Files.createDirectories(out);
    List<String> args = new ArrayList<>(List.of("-usejavacp", "-color:never", "-d", out.toString()));
    args.addAll(options);
    args.addAll(List.of(sources));
    return !dotty.tools.dotc.Main.process(args.toArray(new String[0])).hasErrors();
  }

  public static void main(String[] args) throws Exception {
    Path out = Path.of(args[0]);
    List<String> options = List.of(args).subList(1, args.length);
    Path scratch = Files.createDirectories(out.resolveSibling(out.getFileName() + "-noise"));

    ExecutorService pool = Executors.newFixedThreadPool(4);
    List<Future<Boolean>> results = new ArrayList<>();
    for (int group = 1; group <= 4; group++) {
      final int n = group;
      Path source = scratch.resolve("Noise" + n + ".scala");
      Files.writeString(source, noise(n));
      results.add(pool.submit(() -> compile(scratch.resolve("out" + n), options, source.toString())));
      if (n == 2) results.add(pool.submit(() -> compile(out, options, "Verona.scala", "Knot.scala")));
    }
    boolean ok = true;
    for (Future<Boolean> result : results) ok &= result.get();
    pool.shutdown();
    System.exit(ok ? 0 : 1);
  }
}

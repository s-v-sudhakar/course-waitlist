package com.example.waitlist;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Small command-line demo. Pass a script file as the first argument, or type commands. */
public final class Cli {

    private static final String PREREQUISITE = "CS101";

    private Cli() {
    }

    public static void main(String[] args) throws IOException {
        InMemoryLearnerRecords records = new InMemoryLearnerRecords();
        for (String id : List.of("alice", "bob", "carol", "dan")) {
            records.add(id, PREREQUISITE);
        }
        records.add("erin"); // has not completed the prerequisite
        EnrollmentService service = new EnrollmentService(2, PREREQUISITE, records);

        boolean scripted = args.length > 0;
        try (BufferedReader in = scripted
                ? Files.newBufferedReader(Path.of(args[0]))
                : new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            if (!scripted) {
                System.out.println("Commands: enroll|drop|grant|revoke <learner>, status, quit");
            }
            run(service, records, in, System.out, scripted);
        }
    }

    private static void run(EnrollmentService service, InMemoryLearnerRecords records,
                            BufferedReader in, PrintStream out, boolean echo) throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            String command = line.split("#", 2)[0].trim();
            if (command.isEmpty()) {
                continue;
            }
            if (echo) {
                out.println("> " + command);
            }
            String[] parts = command.split("\\s+");
            String id = parts.length == 2 ? parts[1] : null;
            switch (parts[0]) {
                case "enroll" -> print(out, service.enroll(id));
                case "drop" -> print(out, service.drop(id));
                case "grant" -> out.println(id != null && records.complete(id, PREREQUISITE)
                        ? "OK" : "INVALID_REQUEST");
                case "revoke" -> out.println(id != null && records.revoke(id, PREREQUISITE)
                        ? "OK" : "INVALID_REQUEST");
                case "status" -> {
                    Snapshot s = service.snapshot();
                    out.println("enrolled " + s.enrolled() + " (capacity " + s.capacity() + "), waitlist "
                            + s.waitlisted());
                }
                case "quit" -> {
                    return;
                }
                default -> out.println("INVALID_REQUEST");
            }
        }
    }

    private static void print(PrintStream out, Outcome outcome) {
        out.println(outcome.promoted().isEmpty()
                ? outcome.status().name()
                : outcome.status() + ", promoted " + outcome.promoted());
    }
}

/*
 * Pokemon Center - Text User Interface
 * ====================================
 *
 * Runs in the terminal, in the same style as the class EmbeddedSQL template.
 * All SQL lives in center_queries.sql; this file handles the prompts, the
 * waiting queue logic and the operation minigame.
 *
 * Usage: java PokemonCenter <dbname> <port> <user>
 */

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class PokemonCenter {

   // The file holding every SQL query this program runs (keep it in the same folder).
   private static final String QUERY_FILE = "queries.sql";

   // The Pokemon Center the program starts at (a center_id from POKEMON_CENTER).
   private static final int START_CENTER_ID = 1;

   // Possible conditions a Pokemon can arrive with (picked at random).
   private static final String[] STATUSES =
      {"Healthy", "Poisoned", "Burned", "Paralyzed", "Asleep", "Frozen", "Fainted"};

   // Time limit for the operation minigame.
   private static final int GAME_SECONDS = 20;

   // reference to physical database connection.
   private Connection _connection = null;

   // handling the keyboard inputs through a BufferedReader
   static BufferedReader in = new BufferedReader(new InputStreamReader(System.in));

   // query name -> SQL text, loaded from QUERY_FILE
   private final Map<String, String> queries = new HashMap<String, String>();

   private final Random random = new Random();
   private final SimpleDateFormat clock = new SimpleDateFormat("MMM d, h:mm a");

   private int centerId = START_CENTER_ID;
   private String centerName;
   private String centerRegion;
   private int receptionistId;
   private String receptionistName;

   // The trainer who is currently logged in at the front desk.
   private int trainerId;
   private String trainerName;

   public PokemonCenter(String dbname, String dbport, String user, String passwd) throws SQLException {
      System.out.print("Connecting to database...");
      try {
         // constructs the connection URL
         String url = "jdbc:postgresql://localhost:" + dbport + "/" + dbname;
         System.out.println("Connection URL: " + url + "\n");

         // obtain a physical connection
         this._connection = DriverManager.getConnection(url, user, passwd);
         System.out.println("Done");
      } catch (Exception e) {
         System.err.println("Error - Unable to Connect to Database: " + e.getMessage());
         System.out.println("Make sure you started postgres on this machine");
         System.exit(-1);
      }
   }

   public void cleanup() {
      try {
         if (this._connection != null) {
            this._connection.close();
         }
      } catch (SQLException e) {
         
      }
   }

   public static void main(String[] args) {
      if (args.length != 3) {
         System.err.println(
            "Usage: " +
            "java [-classpath <classpath>] " +
            PokemonCenter.class.getName() +
            " <dbname> <port> <user>");
         return;
      }

      PokemonCenter esql = null;
      try {
         // use postgres JDBC driver.
         Class.forName("org.postgresql.Driver").newInstance();
         String dbname = args[0];
         String dbport = args[1];
         String user = args[2];
         esql = new PokemonCenter(dbname, dbport, user, "");

         esql.loadQueries();
         esql.loadCenter();
         esql.assignWaitingPatients();   // in case doctors are free and patients are already waiting
         esql.logIn();                   // the program starts at the front desk

         boolean keepon = true;
         while (keepon) {
            System.out.println();
            System.out.println("MAIN MENU - " + esql.centerName + " Pokemon Center, " + esql.centerRegion
               + " (logged in as " + esql.trainerName + ")");
            System.out.println("---------");
            System.out.println("1. Check in another Pokemon");
            System.out.println("2. View my team");
            System.out.println("3. View the waiting queue");
            System.out.println("4. View the doctors");
            System.out.println("5. Perform an operation (minigame)");
            System.out.println("6. Travel to a different Pokemon Center");
            System.out.println("8. Log out");
            System.out.println("9. < EXIT");

            try {
               switch (readChoice()) {
                  case 1: esql.checkInAnother(); break;
                  case 2: esql.showTeam(); break;
                  case 3: esql.showQueue(); break;
                  case 4: esql.showDoctors(); break;
                  case 5: esql.performOperation(); break;
                  case 6: esql.travel(); break;
                  case 8: esql.logOut(); break;
                  case 9: keepon = false; break;
                  default: System.out.println("Unrecognized choice!"); break;
               }
            } catch (SQLException e) {
               System.err.println("Database error: " + e.getMessage());
            }
         }
      } catch (Exception e) {
         System.err.println(e.getMessage());
      } finally {
         // make sure to close the connection.
         if (esql != null) {
            System.out.print("Disconnecting from database...");
            esql.cleanup();
            System.out.println("Done\n\nBye !");
         }
      }
   }

   
   // Reads the users choice given from the keyboard
   public static int readChoice() throws IOException {
      while (true) {
         System.out.print("Please make your choice: ");
         try {
            return Integer.parseInt(readLine().trim());
         } catch (NumberFormatException e) {
            System.out.println("Your input is invalid!");
         }
      }
   }

   // ------------------------------------------------------------------ Startup

   private void loadQueries() throws IOException {
      BufferedReader file;
      try {
         file = new BufferedReader(new FileReader(QUERY_FILE));
      } catch (IOException e) {
         throw new IOException("Could not find " + QUERY_FILE);
      }
      try {
         String name = null;
         StringBuilder sql = new StringBuilder();
         boolean inBlockComment = false;
         String line;
         while ((line = file.readLine()) != null) {
            String trimmed = line.trim();
            if (inBlockComment) {
               if (trimmed.contains("*/")) inBlockComment = false;
               continue;
            }
            if (trimmed.startsWith("/*")) {
               if (!trimmed.contains("*/")) inBlockComment = true;
               continue;
            }
            if (trimmed.startsWith("-- [") && trimmed.endsWith("]")) {
               saveQuery(name, sql);
               name = trimmed.substring(4, trimmed.length() - 1).trim();
               sql = new StringBuilder();
            } else if (name != null && !trimmed.startsWith("--") && !trimmed.isEmpty()) {
               sql.append(line).append('\n');
            }
         }
         saveQuery(name, sql);
      } finally {
         file.close();
      }
   }

   private void saveQuery(String name, StringBuilder sql) throws IOException {
      if (name == null) return;
      String text = sql.toString().trim();
      if (text.endsWith(";")) text = text.substring(0, text.length() - 1).trim();
      // The JDBC driver can only run one statement at a time.
      if (text.contains(";")) {
         throw new IOException("Query [" + name + "] in " + QUERY_FILE + " has more than one statement. "
            + "Put a -- [name] line before each query.");
      }
      if (text.isEmpty()) throw new IOException("Query [" + name + "] in " + QUERY_FILE + " is empty.");
      queries.put(name, text);
   }

   private void loadCenter() throws SQLException {
      List<Object[]> center = rows("center_city", centerId);
      if (center.isEmpty()) {
         throw new SQLException("There is no POKEMON_CENTER with center_id " + centerId);
      }
      centerName = center.get(0)[0].toString();
      centerRegion = center.get(0)[1].toString();

      // The person at the front desk is a staff member at this center (non-doctors first).
      List<Object[]> desk = rows("front_desk_staff", centerId);
      if (desk.isEmpty()) {
         throw new SQLException("The " + centerName + " Pokemon Center has no STAFF running the front desk.");
      }
      receptionistId = toInt(desk.get(0)[0]);
      receptionistName = desk.get(0)[1].toString();
   }

   // ------------------------------------------------------------------ Front desk

   // Greets a new trainer, creates their TRAINER record, and checks in their first Pokemon.
   // The trainer then stays logged in until they log out.
   private void logIn() throws IOException, SQLException {
      System.out.println();
      say("Hello there! You're visiting the Pokemon Center.");
      say("Welcome to the " + centerName + " branch in the " + centerRegion + " region.");
      say("Let's start by adding a record for you, Trainer.");

      String name = ask("What's your name?");
      while (name.isEmpty()) name = ask("I need a name for the record. What's your name?");
      say("Nice to meet you, " + name + "!");
      String phone = blankToNull(ask("What's your phone number? (press Enter to skip)"));
      String hometown = blankToNull(ask("What's your hometown? (press Enter to skip)"));
      String region = blankToNull(ask("Which region are you from? (press Enter to skip)"));

      trainerId = insertAndGetId("insert_trainer", "last_trainer_id", name, phone, hometown, region);
      trainerName = name;
      say("Thanks, that's everything for your trainer record. You're logged in as " + trainerName + ".");

      checkInPokemon();
   }

   // Menu option: check in another Pokemon for the logged-in trainer,
   // unless they say it's a different trainer (then log out and start over).
   private void checkInAnother() throws IOException, SQLException {
      System.out.println();
      String answer = ask("Checking in another Pokemon for " + trainerName + "? (press Enter for yes, or N for a different trainer)");
      if (answer.equalsIgnoreCase("N") || answer.equalsIgnoreCase("no")) {
         logOut();
      } else {
         checkInPokemon();
      }
   }

   // Logs the current trainer out and starts the front desk over for the next trainer.
   private void logOut() throws IOException, SQLException {
      say("Goodbye, " + trainerName + "! Take care of your Pokemon.");
      trainerId = 0;
      trainerName = null;
      System.out.println("\n----------------------------------------");
      logIn();
   }

   // Registers one Pokemon for the logged-in trainer and opens a visit for it.
   private void checkInPokemon() throws IOException, SQLException {
      // At least One Pokemon must be registered
      Object[] species = null;
      while (species == null) {
         String text = ask("What Pokemon do you want to be registered? (species name or Pokedex number)");
         if (!text.isEmpty()) species = findSpecies(text);
         if (species == null) say("Hmm, I couldn't find that in the Pokedex.");
      }
      int dexNum = toInt(species[0]);
      String speciesName = species[1].toString();
      int baseHp = species[2] == null ? 50 : toInt(species[2]);

      String nickname = blankToNull(ask("A " + speciesName + "! Does it have a nickname? (press Enter to skip)"));
      String name = nickname != null ? nickname : speciesName;

      int level = -1;
      while (level < 1 || level > 100) {
         String text = ask("What level is " + name + "? (1-100)");
         try {
            level = Integer.parseInt(text);
         } catch (NumberFormatException e) {
            level = -1;
         }
         if (level < 1 || level > 100) say("Please enter a level from 1 to 100.");
      }

      String gender;
      while (true) {
         gender = ask("Is " + name + " male or female? (M/F, press Enter to skip)").toUpperCase();
         if (gender.isEmpty() || gender.equals("M") || gender.equals("F")) break;
         say("Please type M or F, or press Enter to skip.");
      }
      gender = blankToNull(gender);

      // ---- Roll the Pokemon's condition ----
      int maxHp = (2 * baseHp * level) / 100 + level + 10;   // simplified version of the games' HP formula
      String status = STATUSES[random.nextInt(STATUSES.length)];
      int hp = status.equals("Fainted") ? 0 : 1 + random.nextInt(maxHp);
      boolean serious = status.equals("Fainted") || hp * 4 < maxHp;   // fainted or under 25% HP

      // ---- Save the Pokemon and its visit in one transaction ----
      // Either both are saved, or neither is.
      int visitId;
      _connection.setAutoCommit(false);
      try {
         int pokemonId = insertAndGetId("insert_pokemon", "last_pokemon_id",
            trainerId, dexNum, nickname, level, gender, maxHp);
         visitId = insertAndGetId("insert_visit", "last_visit_id",
            pokemonId, centerId, receptionistId, status, hp, serious);
         _connection.commit();
      } catch (SQLException e) {
         _connection.rollback();
         say("Sorry, something went wrong saving your records. Nothing was saved.");
         throw e;
      } finally {
         _connection.setAutoCommit(true);
      }

      // ---- Tell the trainer what happens next ----
      say("Thank you! Let me take a look at " + name + "...");
      System.out.println();
      System.out.println("   " + name + "  Lv." + level);
      System.out.println("   HP " + hpBar(hp, maxHp) + "  " + hp + "/" + maxHp);
      System.out.println("   Status: " + status);
      System.out.println();

      if (serious) {
         int minutes = estimateMinutes(status, hp, maxHp);
         String doctor = assignDoctor(visitId, status);
         if (doctor != null) {
            say("Oh no, this is serious! Dr. " + doctor + " will treat " + name + " right away.");
            say("It should take about " + minutes + " minutes.");
         } else {
            say("Oh no, this is serious! All of our doctors are busy right now.");
            if (offerTransfer(visitId, name, minutes)) return;
            int place = toInt(rows("count_waiting_emergencies", centerId).get(0)[0]);
            say("A doctor will be with you shortly. You are number " + place + " in line.");
            say("Treatment should take about " + minutes + " minutes once it starts.");
         }
         say("Your visit number is #" + visitId + ". You can check on " + name + " in the waiting queue.");
      } else {
         say("Nothing serious! We'll take " + name + " to the healing counter.");
         healAtCounter(visitId, name, status, hp, maxHp);
      }
   }

   // Returns {dex_num, species_name, base_hp}, or null if the species isn't found.
   private Object[] findSpecies(String text) throws SQLException {
      List<Object[]> found = text.matches("\\d+")
         ? rows("find_species_by_number", Integer.parseInt(text))
         : rows("find_species_by_name", text);
      return found.isEmpty() ? null : found.get(0);
   }

   // Prints a little healing animation, lists the items used, then checks the Pokemon out.
   private void healAtCounter(int visitId, String name, String status, int hp, int maxHp) throws SQLException {
      System.out.print("\n   Healing");
      for (int i = 0; i < 10; i++) {
         pause(300);
         System.out.print(" .");
         System.out.flush();
      }
      System.out.println("  *ding ding ding-ding!*\n");

      // Pick the items: a Potion for missing HP, plus a cure for the status condition.
      List<String> wanted = new ArrayList<String>();
      if (hp < maxHp) wanted.add("Potion");
      String cure = cureFor(status);
      if (cure != null) wanted.add(cure);

      List<String> used = new ArrayList<String>();
      for (String item : wanted) {
         String[] found = recordItem(visitId, item);
         if (found != null) used.add(found[0] + " (" + found[1] + ")");
         else used.add(item + " (out of stock - not in the ITEM table)");
      }
      update("check_out_visit", visitId);

      System.out.println("   Items used:");
      if (used.isEmpty()) {
         System.out.println("     - None needed, just a quick check-up");
      } else {
         for (String item : used) System.out.println("     - " + item);
      }
      System.out.println();
      System.out.println("   HP " + hpBar(maxHp, maxHp) + "  " + maxHp + "/" + maxHp);
      System.out.println("   Status: Healthy\n");
      say(name + " is back to full health! We hope to see you again!");
   }

   private int estimateMinutes(String status, int hp, int maxHp) {
      int missingPercent = 100 - hp * 100 / maxHp;
      int minutes = 10 + missingPercent / 5;       // 10-30 minutes depending on HP
      if (status.equals("Fainted")) minutes += 15;
      else if (!status.equals("Healthy")) minutes += 5;
      return minutes;
   }

   // ------------------------------------------------------------------ Travelling between centers

   // Every center as {center_id, city, region, staff, doctors, free_doctors, waiting}.
   // A center "has a doctor available" when it has more free doctors than patients waiting.
   private int available(Object[] center) {
      return toInt(center[5]) - toInt(center[6]);
   }

   // Called when all doctors here are busy. Lists other centers with a doctor available
   // and offers to move the Pokemon there. Returns true if it was transferred.
   private boolean offerTransfer(int visitId, String name, int minutes)
         throws IOException, SQLException {
      List<Object[]> options = new ArrayList<Object[]>();
      for (Object[] c : rows("all_centers")) {
         if (toInt(c[0]) != centerId && available(c) > 0) options.add(c);
      }
      if (options.isEmpty()) return false;   // nowhere better to go, so wait here

      say("But these Pokemon Centers have a doctor available right now:");
      List<Object[]> table = new ArrayList<Object[]>();
      for (int i = 0; i < options.size(); i++) {
         Object[] c = options.get(i);
         table.add(new Object[] {i + 1, c[1], c[2], available(c)});
      }
      printTable(new String[] {"#", "City", "Region", "Doctors available"}, table);
      String pick = ask("Do you want us to transfer " + name + " to one of them? (number, or press Enter to wait here)");
      int index;
      try {
         index = Integer.parseInt(pick) - 1;
      } catch (NumberFormatException e) {
         index = -1;
      }
      if (index < 0 || index >= options.size()) return false;

      // Move the visit, then the trainer goes along with their Pokemon.
      Object[] target = options.get(index);
      update("transfer_visit", target[0], visitId);
      say("We'll send " + name + " to " + target[1] + " right away. Safe travels!");
      // Arriving hands waiting patients (oldest first, including this one) to free doctors.
      arriveAt(toInt(target[0]));

      List<Object[]> treating = rows("visit_doctor", visitId);
      if (!treating.isEmpty()) {
         String doctor = treating.get(0)[0].toString();
         say("We were expecting " + name + "! Dr. " + doctor + " will start treatment right away.");
         say("It should take about " + minutes + " minutes.");
      } else {
         // Someone else got here first; wait in line at this center instead.
         int place = toInt(rows("count_waiting_emergencies", centerId).get(0)[0]);
         say("We were expecting " + name + "! A doctor will be with you shortly. You are number " + place + " in line.");
      }
      say("Your visit number is #" + visitId + ". You can check on " + name + " in the waiting queue.");
      return true;
   }

   // Menu option: list every center and move the trainer to the one they pick.
   private void travel() throws IOException, SQLException {
      List<Object[]> centers = rows("all_centers");
      List<Object[]> table = new ArrayList<Object[]>();
      for (int i = 0; i < centers.size(); i++) {
         Object[] c = centers.get(i);
         String note;
         if (toInt(c[0]) == centerId) note = "You are here";
         else if (toInt(c[3]) == 0) note = "Closed (no staff)";
         else if (toInt(c[4]) == 0) note = "No doctors on staff";
         else if (available(c) > 0) note = "Doctor available";
         else note = "All doctors busy";
         table.add(new Object[] {i + 1, c[1], c[2], c[5] + "/" + c[4], c[6], note});
      }
      System.out.println("\nPOKEMON CENTERS");
      printTable(new String[] {"#", "City", "Region", "Doctors free", "Waiting", ""}, table);

      String pick = prompt("Which center do you want to travel to? (number, or press Enter to stay): ");
      int index;
      try {
         index = Integer.parseInt(pick) - 1;
      } catch (NumberFormatException e) {
         index = -1;
      }
      if (index < 0 || index >= centers.size() || toInt(centers.get(index)[0]) == centerId) {
         System.out.println("You stay at the " + centerName + " Pokemon Center.");
         return;
      }
      if (toInt(centers.get(index)[3]) == 0) {
         System.out.println("That Pokemon Center is closed (it has no staff).");
         return;
      }
      arriveAt(toInt(centers.get(index)[0]));
      say("Welcome, " + trainerName + "! How can we help your Pokemon today?");
   }

   // Switches the front desk to another center and lets its free doctors take waiting patients.
   private void arriveAt(int newCenterId) throws SQLException {
      int oldCenterId = centerId;
      centerId = newCenterId;
      try {
         loadCenter();
      } catch (SQLException e) {
         centerId = oldCenterId;   // couldn't open the new center; stay where we were
         loadCenter();
         throw e;
      }
      System.out.println("\n----------------------------------------");
      System.out.println("   You arrive at the " + centerName + " Pokemon Center (" + centerRegion + ").");
      System.out.println("----------------------------------------");
      assignWaitingPatients();
   }

   // ------------------------------------------------------------------ Doctors and the queue

   // Gives the visit to a free doctor. Returns the doctor's name, or null if everyone is busy.
   private String assignDoctor(int visitId, String status) throws SQLException {
      List<Object[]> free = rows("find_free_doctor", centerId);
      if (free.isEmpty()) return null;
      update("start_operation", visitId, free.get(0)[0], procedureFor(status));
      return free.get(0)[1].toString();
   }

   // Hands waiting emergencies (oldest first) to any doctors who are free.
   private void assignWaitingPatients() throws SQLException {
      while (true) {
         List<Object[]> next = rows("next_waiting_emergency", centerId);
         if (next.isEmpty()) return;
         String doctor = assignDoctor(toInt(next.get(0)[0]), String.valueOf(next.get(0)[1]));
         if (doctor == null) return;
         System.out.println("** Announcement: Dr. " + doctor + " is now treating " + next.get(0)[2] + "! **");
      }
   }

   // Every Pokemon the logged-in trainer has registered, and where it is right now.
   private void showTeam() throws SQLException {
      List<Object[]> team = rows("trainer_team", trainerId);
      if (team.isEmpty()) {
         System.out.println("\n" + trainerName + " has no Pokemon registered yet.");
         return;
      }
      List<Object[]> table = new ArrayList<Object[]>();
      for (Object[] p : team) {
         String where;
         if (p[5] == null) where = "Not checked in";
         else if (p[7] != null) where = "Healed and returned";
         else if (p[9] != null) where = "In surgery with Dr. " + p[9];
         else if (Boolean.TRUE.equals(p[8])) where = "Waiting for a doctor";
         else where = "At the healing counter";
         table.add(new Object[] {p[0], p[1], p[2], p[3], p[4], p[6], where});
      }
      System.out.println("\n" + trainerName.toUpperCase() + "'S TEAM");
      printTable(new String[] {"Pokemon", "Species", "Level", "Gender", "Max HP", "Arrived as", "Where now"}, table);
      System.out.println("total: " + team.size() + " Pokemon");
   }

   // Every Pokemon still checked in, in the order they arrived.
   private void showQueue() throws SQLException {
      List<Object[]> visits = rows("waiting_queue", centerId);
      if (visits.isEmpty()) {
         System.out.println("\nNo Pokemon are checked in right now.");
         return;
      }
      List<Object[]> table = new ArrayList<Object[]>();
      int waiting = 0;
      for (Object[] v : visits) {
         String where;
         if (v[9] != null) where = "In surgery with Dr. " + v[9];
         else if (Boolean.TRUE.equals(v[8])) where = "Waiting for a doctor (#" + (++waiting) + " in line)";
         else where = "At the healing counter";
         table.add(new Object[] {"#" + v[0], v[1], v[2], v[3], v[4], v[5] + "/" + v[6], time(v[7]), where});
      }
      System.out.println("\nWAITING QUEUE - " + centerName);
      printTable(new String[] {"Visit", "Pokemon", "Species", "Trainer", "Status", "HP", "Checked in", "Where"}, table);
      System.out.println("total: " + visits.size() + " checked in, " + waiting + " waiting for a doctor");
   }

   private void showDoctors() throws SQLException {
      List<Object[]> doctors = rows("doctors_board", centerId);
      if (doctors.isEmpty()) {
         System.out.println("\nThis center has no doctors on staff.");
         return;
      }
      List<Object[]> table = new ArrayList<Object[]>();
      for (Object[] d : doctors) {
         boolean busy = d[4] != null;
         table.add(new Object[] {"Dr. " + d[0], busy ? "In surgery" : "Free",
            busy ? d[1] : "", busy ? d[2] : "", busy ? time(d[3]) : ""});
      }
      System.out.println("\nDOCTORS - " + centerName);
      printTable(new String[] {"Doctor", "Status", "Patient", "Procedure", "Since"}, table);
   }

   // ------------------------------------------------------------------ Operation minigame

   // A doctor stays busy until their operation is finished. Finishing it is the minigame:
   // type the items the doctor calls for, in order, before time runs out.
   private void performOperation() throws IOException, SQLException {
      List<Object[]> ops = rows("operations_in_progress", centerId);
      if (ops.isEmpty()) {
         System.out.println("\nNo operations are in progress right now.");
         return;
      }

      System.out.println("\nOPERATIONS IN PROGRESS");
      for (int i = 0; i < ops.size(); i++) {
         Object[] op = ops.get(i);
         System.out.println((i + 1) + ". Dr. " + op[0] + " - " + op[1] + " (" + op[2] + ")");
      }
      String pick = prompt("Which operation? (Press 1, or press Enter to cancel): ");
      int index;
      try {
         index = Integer.parseInt(pick) - 1;
      } catch (NumberFormatException e) {
         index = -1;
      }
      if (index < 0 || index >= ops.size()) {
         System.out.println("Cancelled.");
         return;
      }

      String doctor = ops.get(index)[0].toString();
      String patient = ops.get(index)[1].toString();
      int visitId = toInt(ops.get(index)[3]);
      List<Object[]> items = rows("random_items");

      String outcome = null;
      long started = System.currentTimeMillis();
      if (items.isEmpty()) {
         outcome = "Success";   // no items in the ITEM table, so there's nothing to play
      } else {
         StringBuilder order = new StringBuilder();
         for (int i = 0; i < items.size(); i++) order.append(i == 0 ? "" : "  ->  ").append(items.get(i)[1]);
         System.out.println();
         System.out.println("Dr. " + doctor + ": Quick, I need these items, in this order:");
         System.out.println("   " + order);
         System.out.println("You have " + GAME_SECONDS + " seconds. Type each item and press Enter.");
         System.out.println("Three wrong items means complications!");
         prompt("Press Enter when you're ready...");
         started = System.currentTimeMillis();

         int next = 0, mistakes = 0;
         while (outcome == null) {
            String typed = prompt("Item " + (next + 1) + " of " + items.size() + ": ");
            long seconds = (System.currentTimeMillis() - started) / 1000;
            String wanted = items.get(next)[1].toString().trim();
            if (seconds > GAME_SECONDS) {
               System.out.println("   Too slow! That took " + seconds + " seconds.");
               outcome = "Complications";
            } else if (typed.equalsIgnoreCase(wanted)) {
               next++;
               System.out.println("   Got it: " + wanted + "!");
               if (next == items.size()) outcome = "Success";
            } else {
               mistakes++;
               System.out.println("   That's not the right item! (" + mistakes + "/3 mistakes)");
               if (mistakes >= 3) outcome = "Complications";
            }
         }
      }
      long seconds = (System.currentTimeMillis() - started) / 1000;

      finishOperation(visitId, outcome, items);
      System.out.println();
      if (outcome.equals("Success")) System.out.println(patient + " pulled through! (" + seconds + " seconds)");
      else System.out.println("There were complications, but " + patient + " is stable.");
      System.out.println("Outcome recorded: " + outcome + ". " + patient + " has been checked out.");

      // The doctor is free again, so they take the next patient in line (if any).
      assignWaitingPatients();
   }

   // Closes the operation, records the items used, and checks the Pokemon out.
   private void finishOperation(int visitId, String outcome, List<Object[]> items) throws SQLException {
      _connection.setAutoCommit(false);
      try {
         update("finish_operation", outcome, visitId);
         for (Object[] item : items) update("record_item_used", visitId, item[0]);
         update("check_out_visit", visitId);
         _connection.commit();
      } catch (SQLException e) {
         _connection.rollback();
         throw e;
      } finally {
         _connection.setAutoCommit(true);
      }
   }

   // ------------------------------------------------------------------ Reports

   // Runs the assignment queries (report_1 ... report_6 in center_queries.sql).
   private void reportsMenu() throws IOException, SQLException {
      System.out.println();
      System.out.println("REPORTS");
      System.out.println("-------");
      System.out.println("1. Pokemon owned by a trainer");
      System.out.println("2. Pokemon still admitted at a Pokemon Center");
      System.out.println("3. Doctors who performed an emergency operation");
      System.out.println("4. Pokemon admitted more than once");
      System.out.println("5. Number of visits at each Pokemon Center");
      System.out.println("6. Items used 2 or more times");
      System.out.println("9. < Back");

      switch (readChoice()) {
         case 1: {
            String name = prompt("\tEnter trainer name (press Enter for " + trainerName + "): ");
            report("report_1", name.isEmpty() ? trainerName : name);
            break;
         }
         case 2: {
            String city = prompt("\tEnter city (press Enter for " + centerName + "): ");
            report("report_2", city.isEmpty() ? centerName : city);
            break;
         }
         case 3: report("report_3"); break;
         case 4: report("report_4"); break;
         case 5: report("report_5"); break;
         case 6: report("report_6"); break;
         case 9: break;
         default: System.out.println("Unrecognized choice!"); break;
      }
   }

   // Runs a query and prints the result with the column names from the query.
   private void report(String queryName, Object... params) throws SQLException {
      PreparedStatement ps = _connection.prepareStatement(sql(queryName));
      try {
         bind(ps, params);
         ResultSet rs = ps.executeQuery();
         ResultSetMetaData meta = rs.getMetaData();
         String[] headers = new String[meta.getColumnCount()];
         for (int i = 0; i < headers.length; i++) headers[i] = meta.getColumnName(i + 1);
         List<Object[]> table = new ArrayList<Object[]>();
         while (rs.next()) {
            Object[] row = new Object[headers.length];
            for (int i = 0; i < headers.length; i++) {
               Object value = rs.getObject(i + 1);
               row[i] = value instanceof Timestamp ? time(value) : value;
            }
            table.add(row);
         }
         rs.close();
         System.out.println();
         printTable(headers, table);
         System.out.println("total row(s): " + table.size());
      } finally {
         ps.close();
      }
   }

   // ------------------------------------------------------------------ Small helpers

   // Records one of the item in ITEM_USED. Returns {item name, effect} as stored in the
   // ITEM table, or null if that item isn't in your ITEM table (then it's skipped).
   private String[] recordItem(int visitId, String itemName) throws SQLException {
      List<Object[]> found = rows("find_item_by_name", itemName);
      if (found.isEmpty()) return null;
      update("record_item_used", visitId, found.get(0)[0]);
      String effect = found.get(0)[2] == null ? "no description" : found.get(0)[2].toString();
      return new String[] {found.get(0)[1].toString(), effect};
   }

   private String cureFor(String status) {
      if (status.equals("Poisoned")) return "Antidote";
      if (status.equals("Burned")) return "Burn Heal";
      if (status.equals("Paralyzed")) return "Paralyze Heal";
      if (status.equals("Asleep")) return "Awakening";
      if (status.equals("Frozen")) return "Ice Heal";
      return null;
   }

   private String procedureFor(String status) {
      if (status.equals("Fainted")) return "Revival";
      if (status.equals("Poisoned")) return "Detoxification";
      if (status.equals("Burned")) return "Burn treatment";
      if (status.equals("Paralyzed")) return "Nerve treatment";
      if (status.equals("Asleep")) return "Wake-up treatment";
      if (status.equals("Frozen")) return "Thawing";
      return "HP restoration";
   }

   private String hpBar(int hp, int maxHp) {
      int filled = Math.round(20f * hp / maxHp);
      StringBuilder bar = new StringBuilder("[");
      for (int i = 0; i < 20; i++) bar.append(i < filled ? '#' : '-');
      return bar.append("]").toString();
   }

   // The front-desk staff member speaks.
   private void say(String text) {
      System.out.println(receptionistName + ": " + text);
   }

   // The front-desk staff member asks a question and waits for the answer.
   private String ask(String question) throws IOException {
      say(question);
      return prompt("> ");
   }

   private static String prompt(String text) throws IOException {
      System.out.print(text);
      return readLine().trim();
   }

   private static String readLine() throws IOException {
      String line = in.readLine();
      if (line == null) throw new IOException("No more input.");
      return line;
   }

   private static void pause(int millis) {
      try {
         Thread.sleep(millis);
      } catch (InterruptedException e) {
         // ignored.
      }
   }

   private String blankToNull(String s) {
      return s == null || s.isEmpty() ? null : s;
   }

   private int toInt(Object o) {
      return ((Number) o).intValue();
   }

   private String time(Object timestamp) {
      return timestamp == null ? "" : clock.format((Timestamp) timestamp);
   }

   // Prints rows as a table with lined-up columns.
   private void printTable(String[] headers, List<Object[]> rows) {
      int[] width = new int[headers.length];
      for (int i = 0; i < headers.length; i++) width[i] = headers[i].length();
      for (Object[] row : rows)
         for (int i = 0; i < headers.length; i++) width[i] = Math.max(width[i], text(row[i]).length());

      StringBuilder line = new StringBuilder();
      StringBuilder dashes = new StringBuilder();
      for (int i = 0; i < headers.length; i++) {
         line.append(pad(headers[i], width[i])).append(i < headers.length - 1 ? " | " : "");
         for (int j = 0; j < width[i]; j++) dashes.append('-');
         if (i < headers.length - 1) dashes.append("-+-");
      }
      System.out.println(line);
      System.out.println(dashes);
      for (Object[] row : rows) {
         line = new StringBuilder();
         for (int i = 0; i < headers.length; i++) {
            line.append(pad(text(row[i]), width[i])).append(i < headers.length - 1 ? " | " : "");
         }
         System.out.println(line);
      }
   }

   private String text(Object o) {
      return o == null ? "" : o.toString();
   }

   private String pad(String s, int width) {
      StringBuilder b = new StringBuilder(s);
      while (b.length() < width) b.append(' ');
      return b.toString();
   }

   // ------------------------------------------------------------------ Running queries

   // Looks up a query from center_queries.sql by its name.
   private String sql(String queryName) throws SQLException {
      String text = queries.get(queryName);
      if (text == null) throw new SQLException("No query named [" + queryName + "] in " + QUERY_FILE);
      return text;
   }

   // Runs a SELECT and returns every row as an Object[].
   private List<Object[]> rows(String queryName, Object... params) throws SQLException {
      PreparedStatement ps = _connection.prepareStatement(sql(queryName));
      try {
         bind(ps, params);
         ResultSet rs = ps.executeQuery();
         int n = rs.getMetaData().getColumnCount();
         List<Object[]> result = new ArrayList<Object[]>();
         while (rs.next()) {
            Object[] row = new Object[n];
            for (int i = 0; i < n; i++) row[i] = rs.getObject(i + 1);
            result.add(row);
         }
         rs.close();
         return result;
      } finally {
         ps.close();
      }
   }

   // Runs an INSERT, UPDATE or DELETE.
   private void update(String queryName, Object... params) throws SQLException {
      PreparedStatement ps = _connection.prepareStatement(sql(queryName));
      try {
         bind(ps, params);
         ps.executeUpdate();
      } finally {
         ps.close();
      }
   }

   // Runs an INSERT, then the matching "last_..._id" query to get the new serial key.
   // currval() gives the last id this connection created, so it's safe even with other users.
   private int insertAndGetId(String insertQuery, String lastIdQuery, Object... params) throws SQLException {
      update(insertQuery, params);
      return toInt(rows(lastIdQuery).get(0)[0]);
   }

   private void bind(PreparedStatement ps, Object... params) throws SQLException {
      for (int i = 0; i < params.length; i++) {
         if (params[i] == null) ps.setNull(i + 1, Types.VARCHAR);   // only optional text columns are ever null
         else ps.setObject(i + 1, params[i]);
      }
   }
}
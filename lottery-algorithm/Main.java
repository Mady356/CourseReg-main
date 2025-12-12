import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Main {
    public static void main(String[] args) {
        // CSV path - use command line argument if provided, otherwise use default
        // Try multiple possible paths depending on where the program is run from
        String csvPath;
        if (args.length > 0) {
            csvPath = args[0];
        } else {
            // Try common paths: from project root, or from lottery-algorithm directory
            String[] possiblePaths = {"data/student.csv", "../data/student.csv"};
            csvPath = null;
            for (String path : possiblePaths) {
                if (new File(path).exists()) {
                    csvPath = path;
                    break;
                }
            }
            if (csvPath == null) {
                csvPath = "data/student.csv"; // Default fallback
            }
        }
        
        // Check if file exists
        File csvFile = new File(csvPath);
        if (!csvFile.exists()) {
            System.err.println("Error: CSV file not found at: " + csvPath);
            System.err.println("Current working directory: " + System.getProperty("user.dir"));
            System.err.println("Please provide the correct path to student.csv as a command line argument.");
            return;
        }
        
        // ----- load students from CSV -----
        List<students> studentList = loadStudentsFromCSV(csvPath);
        System.out.println("Loaded " + studentList.size() + " students from CSV");
        
        // ----- create class requests from student data -----
        List<ClassRequest> requests = new ArrayList<>();
        Set<String> uniqueCourseIds = new HashSet<>();
        
        for (students s : studentList) {
            int rank = 1;
            for (String courseId : s.requestedClasses) {
                if (rank <= 4) { // ClassRequest only allows ranks 1-4
                    requests.add(new ClassRequest(s.studentId, courseId, rank));
                    uniqueCourseIds.add(courseId);
                    rank++;
                }
            }
        }
        
        System.out.println("Created " + requests.size() + " class requests");
        System.out.println("Unique courses requested: " + uniqueCourseIds.size());
        
        // ----- create classes for all requested courses -----
        // Using default capacity of 30 seats per course
        List<classes> courseList = new ArrayList<>();
        for (String courseId : uniqueCourseIds) {
            courseList.add(new classes(courseId, "01", 30, 0, 1.0));
        }
        
        System.out.println("Created " + courseList.size() + " course sections");
        System.out.println();
        
        // ----- run lottery -----
        LotteryEngine engine = new LotteryEngine();
        Map<String, List<students>> result =
                engine.runLottery(studentList, courseList, requests);

        // ----- print results -----
        System.out.println("=== LOTTERY RESULTS ===");
        for (Map.Entry<String, List<students>> entry : result.entrySet()) {
            String courseId = entry.getKey();
            List<students> enrolled = entry.getValue();

            System.out.println("\nCourse " + courseId + " enrollments (" + enrolled.size() + " students):");
            for (students s : enrolled) {
                System.out.println("  - " + s.name + " (" + s.studentId + ")");
            }
        }
        
        // Print summary statistics
        System.out.println("\n=== SUMMARY ===");
        int totalEnrolled = 0;
        for (List<students> enrolled : result.values()) {
            totalEnrolled += enrolled.size();
        }
        System.out.println("Total students enrolled: " + totalEnrolled);
        System.out.println("Total course sections: " + result.size());
    }
    
    /**
     * Loads students from CSV file.
     * CSV format: student_id,name,past_classes,requested_classes,grad_year,major_status
     */
    private static List<students> loadStudentsFromCSV(String filepath) {
        List<students> studentList = new ArrayList<>();
        
        try (BufferedReader br = new BufferedReader(new FileReader(filepath))) {
            String line = br.readLine(); // Skip header
            
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                
                try {
                    int firstComma = line.indexOf(',');
                    int secondComma = line.indexOf(',', firstComma + 1);
                    int firstBracket = line.indexOf('[');
                    int firstCloseBracket = line.indexOf(']');
                    int secondBracket = (firstCloseBracket != -1) ? line.indexOf('[', firstCloseBracket + 1) : -1;
                    int secondCloseBracket = (secondBracket != -1) ? line.indexOf(']', secondBracket + 1) : -1;
                    
                    if (firstComma == -1 || secondComma == -1) {
                        continue;
                    }
                    
                    String studentId = line.substring(0, firstComma).trim();
                    String name = line.substring(firstComma + 1, secondComma).trim();
                    
                    // Parse past classes
                    List<String> pastClasses = new ArrayList<>();
                    if (firstBracket != -1 && firstCloseBracket != -1) {
                        String pastClassesStr = line.substring(firstBracket + 1, firstCloseBracket).trim();
                        if (!pastClassesStr.isEmpty()) {
                            String[] courses = pastClassesStr.split(",");
                            for (String course : courses) {
                                pastClasses.add(course.trim());
                            }
                        }
                    }
                    
                    // Parse requested classes
                    List<String> requestedClasses = new ArrayList<>();
                    if (secondBracket != -1 && secondCloseBracket != -1) {
                        String requestedClassesStr = line.substring(secondBracket + 1, secondCloseBracket).trim();
                        if (!requestedClassesStr.isEmpty()) {
                            String[] courses = requestedClassesStr.split(",");
                            for (String course : courses) {
                                requestedClasses.add(course.trim());
                            }
                        }
                    }
                    
                    // Parse remaining fields (grad_year, major_status)
                    // Find the position after the last closing bracket and comma
                    int lastBracketClose = (secondCloseBracket != -1) ? secondCloseBracket : firstCloseBracket;
                    
                    String remaining;
                    if (lastBracketClose != -1 && lastBracketClose < line.length()) {
                        // Find the comma after the last closing bracket
                        int commaPos = line.indexOf(',', lastBracketClose);
                        if (commaPos != -1 && commaPos < line.length() - 1) {
                            remaining = line.substring(commaPos + 1);
                        } else {
                            // Fallback: skip bracket and any whitespace
                            if (lastBracketClose + 1 < line.length()) {
                                remaining = line.substring(lastBracketClose + 1).trim();
                                if (remaining.startsWith(",")) {
                                    remaining = remaining.substring(1).trim();
                                }
                            } else {
                                System.err.println("Error: Invalid line format (no data after brackets): " + line);
                                continue;
                            }
                        }
                    } else {
                        // No brackets found, use position after second comma
                        if (secondComma + 1 < line.length()) {
                            remaining = line.substring(secondComma + 1);
                        } else {
                            System.err.println("Error: Invalid line format (no data after second comma): " + line);
                            continue;
                        }
                    }
                    
                    if (remaining.isEmpty()) {
                        System.err.println("Error: Empty remaining data for line: " + line);
                        continue;
                    }
                    
                    String[] lastParts = remaining.split(",", 2); // Split into max 2 parts
                    
                    if (lastParts.length < 2) {
                        System.err.println("Error: Could not parse grad_year and major_status from: " + remaining);
                        continue;
                    }
                    
                    int gradYear;
                    try {
                        gradYear = Integer.parseInt(lastParts[0].trim());
                    } catch (NumberFormatException e) {
                        System.err.println("Error: Invalid graduation year '" + lastParts[0] + "' in line: " + line);
                        continue;
                    }
                    String majorStatusStr = lastParts[1].trim();
                    
                    // Convert major status string to enum
                    students.MajorStatus majorStatus;
                    if (majorStatusStr.equalsIgnoreCase("CS major")) {
                        majorStatus = students.MajorStatus.CS_MAJOR;
                    } else if (majorStatusStr.equalsIgnoreCase("CS minor")) {
                        majorStatus = students.MajorStatus.CS_MINOR;
                    } else {
                        majorStatus = students.MajorStatus.NON_MAJOR;
                    }
                    
                    students student = new students(
                            studentId, name, pastClasses, requestedClasses, gradYear, majorStatus
                    );
                    studentList.add(student);
                    
                } catch (Exception e) {
                    System.err.println("Error parsing line: " + line);
                    System.err.println("Error: " + e.getMessage());
                    continue;
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading CSV file: " + e.getMessage());
            e.printStackTrace();
        }
        
        return studentList;
    }
}

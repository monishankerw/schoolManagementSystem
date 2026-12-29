package com.school.entity.enums;

import java.util.List;

/**
 * What kind of place a tenant is. All kinds share the same tables and features; only the words on the pages and the
 * classes a new place starts with differ. A "class" is a course (with its year) in a college and a course in a coaching
 * centre; a "section" is a batch there. JSP pages read the words as {@code terms}.
 */
public enum InstitutionType {
    SCHOOL("School", "Class", "Classes", "Section", "Sections", "Teacher", "Teachers", "Class teacher", "Principal",
            "Board", "Class 9", List.of("A"), new String[][]{{"Nursery", "Pre-primary"}, {"Class 1", "Primary"},
            {"Class 2", "Primary"}, {"Class 3", "Primary"}, {"Class 4", "Primary"}, {"Class 5", "Primary"},
            {"Class 6", "Middle"}, {"Class 7", "Middle"}, {"Class 8", "Middle"}, {"Class 9", "Secondary"},
            {"Class 10", "Secondary"}, {"Class 11", "Senior secondary"}, {"Class 12", "Senior secondary"}}),
    COLLEGE("College", "Course", "Courses", "Section", "Sections", "Faculty", "Faculty", "Course coordinator", "Principal",
            "University", "B.Com 1st Year", List.of("A"), new String[][]{{"B.A. 1st Year", "Arts"}, {"B.A. 2nd Year", "Arts"},
            {"B.A. 3rd Year", "Arts"}, {"B.Com 1st Year", "Commerce"}, {"B.Com 2nd Year", "Commerce"},
            {"B.Com 3rd Year", "Commerce"}, {"B.Sc 1st Year", "Science"}, {"B.Sc 2nd Year", "Science"},
            {"B.Sc 3rd Year", "Science"}, {"BCA 1st Year", "Computer applications"},
            {"BCA 2nd Year", "Computer applications"}, {"BCA 3rd Year", "Computer applications"}}),
    COACHING("Coaching centre", "Course", "Courses", "Batch", "Batches", "Teacher", "Teachers", "Batch teacher", "Director",
            "Affiliation", "JEE Main", List.of("Morning", "Evening"), new String[][]{{"Foundation (Class 9-10)", "School subjects"},
            {"JEE", "Engineering entrance"}, {"NEET", "Medical entrance"}, {"CUET", "University entrance"},
            {"SSC & Banking", "Government jobs"}, {"UPSC", "Civil services"}, {"Spoken English", "Language"}});

    private final String label;
    private final String unit;
    private final String units;
    private final String section;
    private final String sections;
    private final String teacher;
    private final String teachers;
    private final String classTeacher;
    private final String head;
    private final String board;
    private final String unitExample;
    private final List<String> startingSections;
    private final String[][] startingClasses;

    InstitutionType(String label, String unit, String units, String section, String sections, String teacher, String teachers,
                    String classTeacher, String head, String board, String unitExample, List<String> startingSections,
                    String[][] startingClasses) {
        this.label = label;
        this.unit = unit;
        this.units = units;
        this.section = section;
        this.sections = sections;
        this.teacher = teacher;
        this.teachers = teachers;
        this.classTeacher = classTeacher;
        this.head = head;
        this.board = board;
        this.unitExample = unitExample;
        this.startingSections = startingSections;
        this.startingClasses = startingClasses;
    }

    public String getLabel() { return label; }
    public String getUnit() { return unit; }
    public String getUnits() { return units; }
    public String getSection() { return section; }
    public String getSections() { return sections; }
    public String getTeacher() { return teacher; }
    public String getTeachers() { return teachers; }
    public String getClassTeacher() { return classTeacher; }
    public String getHead() { return head; }
    public String getBoard() { return board; }
    public String getUnitExample() { return unitExample; }

    public List<String> startingSections() { return startingSections; }

    /** Name and description, in order. */
    public String[][] startingClasses() { return startingClasses.clone(); }
}

package com.school.service;

import com.school.dto.SchoolClassForm;
import com.school.dto.SectionForm;
import com.school.dto.SubjectForm;
import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Subject;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.SchoolClassRepository;
import com.school.repository.SectionRepository;
import com.school.repository.SubjectRepository;
import com.school.repository.TeacherRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Classes, sections and subjects. */
@Service
public class AcademicService {

    private final SchoolClassRepository classRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;
    private final AuditService auditService;
    private final com.school.repository.StudentRepository studentRepository;

    public AcademicService(SchoolClassRepository classRepository, SectionRepository sectionRepository,
                           SubjectRepository subjectRepository, TeacherRepository teacherRepository,
                           AuditService auditService, com.school.repository.StudentRepository studentRepository) {
        this.classRepository = classRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.auditService = auditService;
        this.studentRepository = studentRepository;
    }

    /** Active teachers, for class-teacher selection. */
    @Transactional(readOnly = true)
    public List<com.school.entity.Teacher> activeTeachers() {
        return teacherRepository.findAllActive();
    }

    // ---------- Classes ----------

    @Transactional(readOnly = true)
    public List<SchoolClass> allClasses() {
        return classRepository.findAllByOrderByNumericLevelAsc();
    }

    @Transactional(readOnly = true)
    public SchoolClass getClass(Long id) {
        return classRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Class", id));
    }

    @Transactional
    public SchoolClass saveClass(SchoolClassForm form) {
        String name = form.getName().trim();
        boolean dup = form.getId() == null ? classRepository.existsByNameIgnoreCase(name)
                : classRepository.existsByNameIgnoreCaseAndIdNot(name, form.getId());
        if (dup) {
            throw new DuplicateResourceException("Class '" + name + "' already exists.");
        }
        SchoolClass c = form.getId() == null ? new SchoolClass() : getClass(form.getId());
        c.setName(name);
        c.setNumericLevel(form.getNumericLevel());
        c.setDescription(form.getDescription());
        SchoolClass saved = classRepository.save(c);
        auditService.log(form.getId() == null ? "CREATE" : "UPDATE", "SchoolClass", saved.getId(), name);
        return saved;
    }

    @Transactional
    public void deleteClass(Long id) {
        SchoolClass c = getClass(id);
        if (sectionRepository.countBySchoolClassId(id) > 0) {
            throw new BusinessException("Delete the sections of " + c.getName() + " first.");
        }
        classRepository.delete(c);
        classRepository.flush();
        auditService.log("DELETE", "SchoolClass", id, c.getName());
    }

    // ---------- Sections ----------

    @Transactional(readOnly = true)
    public List<Section> allSections() {
        return sectionRepository.findAllWithDetails();
    }

    @Transactional(readOnly = true)
    public List<Section> sectionsOfClass(Long classId) {
        return sectionRepository.findByClassId(classId);
    }

    @Transactional(readOnly = true)
    public Section getSection(Long id) {
        return sectionRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Section", id));
    }

    @Transactional
    public Section saveSection(SectionForm form) {
        String name = form.getName().trim().toUpperCase();
        boolean dup = form.getId() == null
                ? sectionRepository.existsBySchoolClassIdAndNameIgnoreCase(form.getClassId(), name)
                : sectionRepository.existsBySchoolClassIdAndNameIgnoreCaseAndIdNot(form.getClassId(), name, form.getId());
        if (dup) {
            throw new DuplicateResourceException("Section " + name + " already exists in this class.");
        }
        Section s = form.getId() == null ? new Section() : getSection(form.getId());
        s.setName(name);
        s.setSchoolClass(getClass(form.getClassId()));
        s.setClassTeacher(form.getClassTeacherId() == null ? null
                : teacherRepository.findWithEmployeeById(form.getClassTeacherId())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher", form.getClassTeacherId())));
        s.setCapacity(form.getCapacity());
        s.setRoomNo(form.getRoomNo());
        Section saved = sectionRepository.save(s);
        auditService.log(form.getId() == null ? "CREATE" : "UPDATE", "Section", saved.getId(), saved.getDisplayName());
        return saved;
    }

    @Transactional
    public void deleteSection(Long id) {
        Section s = getSection(id);
        if (studentRepository.existsBySectionId(id)) {
            throw new BusinessException("Section " + s.getDisplayName() + " has students. Move them to another section first.");
        }
        sectionRepository.delete(s);
        sectionRepository.flush();
        auditService.log("DELETE", "Section", id, s.getDisplayName());
    }

    // ---------- Subjects ----------

    @Transactional(readOnly = true)
    public List<Subject> allSubjects() {
        return subjectRepository.findAllWithClass();
    }

    @Transactional(readOnly = true)
    public List<Subject> subjectsOfClass(Long classId) {
        return subjectRepository.findByClassId(classId);
    }

    @Transactional(readOnly = true)
    public Subject getSubject(Long id) {
        return subjectRepository.findWithClassById(id).orElseThrow(() -> new ResourceNotFoundException("Subject", id));
    }

    @Transactional
    public Subject saveSubject(SubjectForm form) {
        String code = form.getCode().trim().toUpperCase();
        if (form.getPassMarks().compareTo(form.getMaxMarks()) > 0) {
            throw new BusinessException("Pass marks cannot exceed maximum marks.");
        }
        boolean dup = form.getId() == null
                ? subjectRepository.existsBySchoolClassIdAndCodeIgnoreCase(form.getClassId(), code)
                : subjectRepository.existsBySchoolClassIdAndCodeIgnoreCaseAndIdNot(form.getClassId(), code, form.getId());
        if (dup) {
            throw new DuplicateResourceException("Subject code " + code + " already exists for this class.");
        }
        Subject s = form.getId() == null ? new Subject() : getSubject(form.getId());
        s.setName(form.getName().trim());
        s.setCode(code);
        s.setSchoolClass(getClass(form.getClassId()));
        s.setMaxMarks(form.getMaxMarks());
        s.setPassMarks(form.getPassMarks());
        Subject saved = subjectRepository.save(s);
        auditService.log(form.getId() == null ? "CREATE" : "UPDATE", "Subject", saved.getId(), saved.getName());
        return saved;
    }

    @Transactional
    public void deleteSubject(Long id) {
        Subject s = getSubject(id);
        subjectRepository.delete(s);
        subjectRepository.flush();
        auditService.log("DELETE", "Subject", id, s.getName());
    }
}

package ro.mycode.onlineschool.teachers.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class TeacherInUseException extends ConflictException {

    public TeacherInUseException(Long id) {
        super("Teacher with id " + id + " still has courses");
    }
}
